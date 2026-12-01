package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.entity.Department;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import com.project.app.entity.User;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.ProjectServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {

    private static final Long PROJECT_ID = 10L;

    private static final CurrentUser STAFF = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
    private static final CurrentUser MANAGER = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Spy
    private ProjectMapper projectMapper = new ProjectMapper();

    @InjectMocks
    private ProjectServiceImpl projectService;

    @Test
    void getProjectDetail_shouldReturnDetail_whenStaffIsMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(PROJECT_ID, 2L))
                .thenReturn(true);
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", true),
                member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(result.getProjectCode()).isEqualTo("PRJ-001");
        assertThat(result.getProjectName()).isEqualTo("Hệ thống HR");
        assertThat(result.isActive()).isTrue();
        assertThat(result.isCanAddMember()).isFalse();
        assertThat(result.getMembers()).hasSize(2);
        assertThat(result.getMembers().get(0).getUserId()).isEqualTo(1L);
        assertThat(result.getMembers().get(0).getFullname()).isEqualTo("佐藤 健司");
        assertThat(result.getMembers().get(0).getDepartmentName()).isEqualTo("開発部");
        assertThat(result.getMembers().get(0).isManager()).isTrue();
        assertThat(result.getMembers().get(1).isManager()).isFalse();
    }

    @Test
    void getProjectDetail_shouldThrowForbiddenAccess_whenStaffIsNotMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(PROJECT_ID, 2L))
                .thenReturn(false);

        assertThatThrownBy(() -> projectService.getProjectDetail(PROJECT_ID))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });

        verify(projectMemberRepository, never()).findActiveMembersWithUser(anyLong());
    }

    @Test
    void getProjectDetail_shouldThrowResourceNotFound_whenProjectMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProjectDetail(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with projectId : '999'");

        verify(projectMemberRepository, never()).findActiveMembersWithUser(anyLong());
    }

    @Test
    void getProjectDetail_shouldAllowManager_whenNotMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanAddMember()).isTrue();
        assertThat(result.getMembers()).hasSize(1);
        verify(projectMemberRepository, never())
                .existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(anyLong(), anyLong());
    }

    @Test
    void getProjectDetail_shouldReturnEmptyMembers_whenProjectHasNoActiveMembers() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of());

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.getMembers()).isEmpty();
    }

    private Project project() {
        return Project.builder()
                .projectId(PROJECT_ID)
                .projectCode("PRJ-001")
                .projectName("Hệ thống HR")
                .isActive(true)
                .build();
    }

    private ProjectMember member(Long userId, String userName, String fullname, boolean isManager) {
        Department department = Department.builder()
                .departmentId(1)
                .departmentCode("DEV")
                .departmentName("開発部")
                .build();
        User user = User.builder()
                .userId(userId)
                .userName(userName)
                .fullname(fullname)
                .departmentId(1)
                .department(department)
                .role(isManager ? "manager" : "staff")
                .build();
        return ProjectMember.builder()
                .id(new ProjectMemberId(PROJECT_ID, userId))
                .isManager(isManager)
                .user(user)
                .build();
    }
}
