package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.response.ManHoursSummaryResponse;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.projection.ManHoursAggregationProjection;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.ManHoursReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManHoursReportServiceImplTest {

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private DailyLogDetailRepository dailyLogDetailRepository;

    @InjectMocks
    private ManHoursReportServiceImpl service;

    private final CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
    private final CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);

    private ManHoursAggregationProjection row(
            String primaryCode, String primaryName, String secondaryCode, String secondaryName, long minutes) {
        return new ManHoursAggregationProjection() {
            @Override
            public String getPrimaryCode() {
                return primaryCode;
            }

            @Override
            public String getPrimaryName() {
                return primaryName;
            }

            @Override
            public String getSecondaryCode() {
                return secondaryCode;
            }

            @Override
            public String getSecondaryName() {
                return secondaryName;
            }

            @Override
            public Long getTotalMinutes() {
                return minutes;
            }
        };
    }

    @Test
    void getManHoursSummary_shouldThrow403_whenStaffAccesses() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);

        assertThatThrownBy(() -> service.getManHoursSummary("2025-04", null, null, "PROJECT_TASK", 1, 20))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });

        verifyNoInteractions(dailyLogDetailRepository);
    }

    @Test
    void getManHoursSummary_shouldAggregateProjectTaskAndFormatOver24Hours() {
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(dailyLogDetailRepository.aggregateByProjectTask(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30), null, null))
                .thenReturn(List.of(
                        row("P001", "Project A", "C001", "Coding", 7200),
                        row("P001", "Project A", "C002", "Testing", 4800),
                        row("P002", "Project B", "C001", "Meeting", 3600)
                ));

        ManHoursSummaryResponse res = service.getManHoursSummary("2025-04", null, null, "PROJECT_TASK", 1, 20);

        assertThat(res.getYearMonth()).isEqualTo("2025-04");
        assertThat(res.getMode()).isEqualTo("PROJECT_TASK");
        assertThat(res.getTotalMinutes()).isEqualTo(15600);
        assertThat(res.getTotalFormatted()).isEqualTo("260:00");
        assertThat(res.getItems()).hasSize(3);
        assertThat(res.getItems().get(0).getTotalFormatted()).isEqualTo("120:00");
        assertThat(res.getPagination().getTotalElements()).isEqualTo(3);
        assertThat(res.getPagination().getTotalPages()).isEqualTo(1);
    }

    @Test
    void getManHoursSummary_shouldSupportDepartmentTaskAndDepartmentProjectWithFilters() {
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(dailyLogDetailRepository.aggregateByDepartmentTask(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30), 1, 2L))
                .thenReturn(List.of(row("D001", "開発第一部", "C001", "Coding", 1500)));
        when(dailyLogDetailRepository.aggregateByDepartmentProject(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30), 1, null))
                .thenReturn(List.of(row("D001", "開発第一部", "P001", "Project A", 12000)));

        ManHoursSummaryResponse deptTask = service.getManHoursSummary("2025-04", 1, 2L, "DEPARTMENT_TASK", 1, 20);
        assertThat(deptTask.getMode()).isEqualTo("DEPARTMENT_TASK");
        assertThat(deptTask.getTotalFormatted()).isEqualTo("25:00");

        ManHoursSummaryResponse deptProj = service.getManHoursSummary("2025-04", 1, null, "DEPARTMENT_PROJECT", 1, 20);
        assertThat(deptProj.getMode()).isEqualTo("DEPARTMENT_PROJECT");
        assertThat(deptProj.getTotalFormatted()).isEqualTo("200:00");
    }

    @Test
    void getManHoursSummary_shouldPaginate20PerPageAndKeepGrandTotal() {
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        List<ManHoursAggregationProjection> twentyFive = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            twentyFive.add(row("P" + String.format("%03d", i), "Project " + i, "C001", "Task", 60));
        }
        when(dailyLogDetailRepository.aggregateByProjectTask(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30), null, null))
                .thenReturn(twentyFive);

        ManHoursSummaryResponse page2 = service.getManHoursSummary("2025-04", null, null, "PROJECT_TASK", 2, 20);

        assertThat(page2.getItems()).hasSize(5);
        assertThat(page2.getTotalMinutes()).isEqualTo(25 * 60);
        assertThat(page2.getTotalFormatted()).isEqualTo("25:00");
        assertThat(page2.getPagination().getPage()).isEqualTo(2);
        assertThat(page2.getPagination().getSize()).isEqualTo(20);
        assertThat(page2.getPagination().getTotalElements()).isEqualTo(25);
        assertThat(page2.getPagination().getTotalPages()).isEqualTo(2);
    }

    @Test
    void getManHoursSummary_shouldThrow400_whenMonthOrModeInvalid() {
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);

        assertThatThrownBy(() -> service.getManHoursSummary("2025-13", null, null, "PROJECT_TASK", 1, 20))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));

        assertThatThrownBy(() -> service.getManHoursSummary("2025-04", null, null, "INVALID_MODE", 1, 20))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }
}

