package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.SelectableUserListResponse;
import com.project.app.entity.Department;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import com.project.app.entity.User;
import com.project.app.mapper.UserMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.UserServiceImpl;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final Long PROJECT_ID = 10L;

    private static final CurrentUser STAFF = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
    private static final CurrentUser MANAGER = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Spy
    private UserMapper userMapper = new UserMapper();

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void getSelectableUsers_shouldThrowForbidden_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        assertThatThrownBy(() -> userService.getSelectableUsers(PROJECT_ID, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
        verify(userRepository, never()).findSelectableUsers(any(), any());
    }

    @Test
    void getSelectableUsers_shouldExcludeProjectMembers_andMapDepartmentName() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID))
                .thenReturn(Optional.of(Project.builder().projectId(PROJECT_ID).build()));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(projectMember(MANAGER.userId(), true)));
        when(userRepository.findSelectableUsers(eq(PROJECT_ID), isNull()))
                .thenReturn(List.of(user(4L, "tanaka hanako", "田中 花子")));

        SelectableUserListResponse result = userService.getSelectableUsers(PROJECT_ID, "   ");

        assertThat(result.getUsers()).hasSize(1);
        assertThat(result.getUsers().get(0).getUserId()).isEqualTo(4L);
        assertThat(result.getUsers().get(0).getUserName()).isEqualTo("tanaka hanako");
        assertThat(result.getUsers().get(0).getFullname()).isEqualTo("田中 花子");
        assertThat(result.getUsers().get(0).getDepartmentName()).isEqualTo("開発部");
    }

    @Test
    void getSelectableUsers_shouldTrimAndEscapeKeyword() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(userRepository.findSelectableUsers(isNull(), eq("a!_b!%"))).thenReturn(List.of());

        SelectableUserListResponse result = userService.getSelectableUsers(null, "  a_b%  ");

        assertThat(result.getUsers()).isEmpty();
        verify(projectRepository, never()).findByProjectIdAndDeletedAtIsNull(any());
    }

    @Test
    void getSelectableUsers_shouldThrowValidationError_whenKeywordTooLong() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);

        assertThatThrownBy(() -> userService.getSelectableUsers(null, "a".repeat(101)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(userRepository, never()).findSelectableUsers(any(), any());
    }

    @Test
    void getSelectableUsers_shouldThrowNotFound_whenExcludeProjectMissing() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getSelectableUsers(999L, null))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(userRepository, never()).findSelectableUsers(any(), any());
    }

    @Test
    void getSelectableUsers_shouldThrowForbidden_whenManagerIsNotProjectManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID))
                .thenReturn(Optional.of(Project.builder().projectId(PROJECT_ID).build()));
        // Là thành viên thường của dự án (is_manager = false) -> không được thêm thành viên.
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(projectMember(MANAGER.userId(), false)));

        assertThatThrownBy(() -> userService.getSelectableUsers(PROJECT_ID, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
        verify(userRepository, never()).findSelectableUsers(any(), any());
    }

    private ProjectMember projectMember(Long userId, boolean isManager) {
        return ProjectMember.builder()
                .id(new ProjectMemberId(PROJECT_ID, userId))
                .isManager(isManager)
                .build();
    }

    private User user(Long userId, String userName, String fullname) {
        return User.builder()
                .userId(userId)
                .userName(userName)
                .fullname(fullname)
                .departmentId(1)
                .department(Department.builder()
                        .departmentId(1)
                        .departmentCode("DEV")
                        .departmentName("開発部")
                        .build())
                .role("staff")
                .password("$2a$10$hash")
                .build();
    }
}
