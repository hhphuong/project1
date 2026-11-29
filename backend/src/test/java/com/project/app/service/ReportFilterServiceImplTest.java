package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.ReportFilterResponse;
import com.project.app.entity.Department;
import com.project.app.entity.User;
import com.project.app.mapper.ReportFilterMapper;
import com.project.app.repository.DepartmentRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.ReportFilterServiceImpl;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportFilterServiceImplTest {

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private ReportFilterMapper reportFilterMapper = new ReportFilterMapper();

    @InjectMocks
    private ReportFilterServiceImpl reportFilterService;

    @Test
    void getFilters_shouldThrowForbiddenAccess_whenCurrentUserIsStaff() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);

        assertThatThrownBy(() -> reportFilterService.getFilters(null, null, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo("FORBIDDEN_ACCESS");
                });

        verifyNoInteractions(departmentRepository, userRepository);
    }

    @Test
    void getFilters_shouldReturnAllActiveDepartmentsAndUsers_whenManagerPassesNoFilters() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        Department dev = Department.builder()
                .departmentId(1)
                .departmentCode("DEV")
                .departmentName("開発部")
                .build();
        User u1 = User.builder()
                .userId(1L)
                .userName("sato kenji")
                .fullname("佐藤 健司")
                .departmentId(1)
                .password("$2a$10$secret")
                .role("manager")
                .build();
        User u2 = User.builder()
                .userId(2L)
                .userName("suzuki haruka")
                .fullname("鈴木 春香")
                .departmentId(1)
                .password("$2a$10$secret")
                .role("staff")
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(departmentRepository.findByDeletedAtIsNullOrderByDepartmentCodeAsc()).thenReturn(List.of(dev));
        when(userRepository.findActiveUsersForFilter(null, null)).thenReturn(List.of(u1, u2));

        ReportFilterResponse response = reportFilterService.getFilters(null, null, "   ");

        assertThat(response.getSelectedDepartmentId()).isNull();
        assertThat(response.getDepartments()).hasSize(1);
        assertThat(response.getDepartments().get(0).getDepartmentCode()).isEqualTo("DEV");
        assertThat(response.getUsers()).hasSize(2);
        assertThat(response.getUsers().get(0).getUserName()).isEqualTo("sato kenji");
        assertThat(response.getUsers().get(1).getUserName()).isEqualTo("suzuki haruka");
        verify(userRepository).findActiveUsersForFilter(null, null);
    }

    @Test
    void getFilters_shouldResolveSelectedDepartmentFromUserId_whenDepartmentIdIsNull() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        User target = User.builder()
                .userId(3L)
                .userName("takahashi aoi")
                .fullname("高橋 葵")
                .departmentId(2)
                .password("$2a$10$secret")
                .role("manager")
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(3L)).thenReturn(Optional.of(target));
        when(departmentRepository.findByDeletedAtIsNullOrderByDepartmentCodeAsc()).thenReturn(List.of());
        when(userRepository.findActiveUsersForFilter(2, "takahashi")).thenReturn(List.of(target));

        ReportFilterResponse response = reportFilterService.getFilters(null, 3L, " takahashi ");

        assertThat(response.getSelectedDepartmentId()).isEqualTo(2);
        assertThat(response.getUsers()).hasSize(1);
        assertThat(response.getUsers().get(0).getUserId()).isEqualTo(3L);
    }

    @Test
    void getFilters_shouldThrowResourceNotFound_whenUserIdDoesNotExistOrIsSoftDeleted() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportFilterService.getFilters(null, 999L, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with userId : '999'");
    }
}
