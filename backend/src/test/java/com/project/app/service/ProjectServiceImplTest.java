package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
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
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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

    // ---------------------------------------------------------------------------------------------
    // API-12: getProjects (SCR-04)
    // ---------------------------------------------------------------------------------------------

    @Test
    void getProjects_shouldFilterByCurrentUser_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.searchProjects(eq(2L), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(
                        member(1L, "sato kenji", "佐藤 健司", true),
                        member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectListResponse result = projectService.getProjects(null, null, 1, 6);

        assertThat(result.isCanCreateProject()).isFalse();
        assertThat(result.getProjects()).hasSize(1);
        ProjectSummaryResponse card = result.getProjects().get(0);
        assertThat(card.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(card.getProjectCode()).isEqualTo("PRJ-001");
        assertThat(card.isActive()).isTrue();
        assertThat(card.isManager()).isFalse();
        assertThat(card.getMemberCount()).isEqualTo(2);
        assertThat(card.getMemberPreviews()).extracting("fullname")
                .containsExactly("佐藤 健司", "鈴木 春香");
        assertThat(result.getPagination().getPage()).isEqualTo(1);
        assertThat(result.getPagination().getSize()).isEqualTo(6);
        assertThat(result.getPagination().getTotalElements()).isEqualTo(1);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(1);
    }

    @Test
    void getProjects_shouldNotFilterByMember_andAllowCreate_whenManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(member(1L, "sato kenji", "佐藤 健司", true)));

        ProjectListResponse result = projectService.getProjects(null, null, 1, 6);

        assertThat(result.isCanCreateProject()).isTrue();
        assertThat(result.getProjects().get(0).isManager()).isTrue();
    }

    @Test
    void getProjects_shouldLimitPreviewsToThree_butCountAllMembers() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(
                        member(1L, "a", "佐藤 健司", false),
                        member(2L, "b", "鈴木 春香", false),
                        member(3L, "c", "高橋 一郎", false),
                        member(4L, "d", "田中 花子", false),
                        member(5L, "e", "伊藤 次郎", false)));

        ProjectSummaryResponse card = projectService.getProjects(null, null, 1, 6).getProjects().get(0);

        assertThat(card.getMemberCount()).isEqualTo(5);
        assertThat(card.getMemberPreviews()).hasSize(3);
        assertThat(card.isManager()).isFalse();
    }

    @Test
    void getProjects_shouldTrimKeyword_escapeLikeChars_andPassIsActive() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), eq("A!_1!%"), eq(Boolean.FALSE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 6), 0));

        ProjectListResponse result = projectService.getProjects("  A_1%  ", false, 2, 6);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository).searchProjects(isNull(), eq("A!_1!%"), eq(Boolean.FALSE),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(6);
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("projectCode")).isNotNull();

        assertThat(result.getProjects()).isEmpty();
        verify(projectMemberRepository, never()).findActiveMembersWithUserByProjectIds(any());
    }

    @Test
    void getProjects_shouldTreatBlankKeywordAsNoFilter_andUseDefaultSize() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        ProjectListResponse result = projectService.getProjects("   ", null, null, null);

        assertThat(result.getPagination().getPage()).isEqualTo(1);
        assertThat(result.getPagination().getSize()).isEqualTo(10);
        assertThat(result.getPagination().getTotalPages()).isZero();
    }

    @Test
    void getProjects_shouldThrowValidationError_whenKeywordTooLong() {
        String longKeyword = "a".repeat(101);

        assertValidationError(() -> projectService.getProjects(longKeyword, null, 1, 6));
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any());
    }

    @Test
    void getProjects_shouldThrowValidationError_whenPageOrSizeInvalid() {
        assertValidationError(() -> projectService.getProjects(null, null, 0, 6));
        assertValidationError(() -> projectService.getProjects(null, null, 1, 0));
        assertValidationError(() -> projectService.getProjects(null, null, 1, 101));
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any());
    }

    private void assertValidationError(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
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
