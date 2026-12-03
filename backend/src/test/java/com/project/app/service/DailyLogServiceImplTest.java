package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.Holiday;
import com.project.app.entity.User;
import com.project.app.mapper.DailyLogMapper;
import com.project.app.repository.DailyLogRepository;
import com.project.app.repository.HolidayRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.DailyLogServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailyLogServiceImplTest {

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DailyLogRepository dailyLogRepository;

    @Mock
    private HolidayRepository holidayRepository;

    @Spy
    private DailyLogMapper dailyLogMapper = new DailyLogMapper();

    @InjectMocks
    private DailyLogServiceImpl dailyLogService;

    @Test
    void getMonthlyDailyLogs_shouldThrowForbiddenAccess_whenStaffRequestsAnotherUser() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);

        assertThatThrownBy(() -> dailyLogService.getMonthlyDailyLogs("2025-04", 1L, true, 1, 10))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo("FORBIDDEN_ACCESS");
                });

        verifyNoInteractions(dailyLogRepository, holidayRepository);
    }

    @Test
    void getMonthlyDailyLogs_shouldThrowResourceNotFound_whenManagerRequestsMissingUser() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dailyLogService.getMonthlyDailyLogs("2025-04", 999L, true, 1, 10))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with userId : '999'");
    }

    @Test
    void getMonthlyDailyLogs_shouldReturnOnlyRecordedLogsAndFullMonthSummary_whenRecordedOnlyTrue() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        User targetUser = User.builder()
                .userId(2L)
                .userName("suzuki haruka")
                .fullname("鈴木 春香")
                .departmentId(1)
                .role("staff")
                .build();

        List<DailyLog> sixLogs = List.of(
                log(1L, 2L, LocalDate.of(2025, 4, 1), 8, 0, 17, 0, 60),
                log(2L, 2L, LocalDate.of(2025, 4, 2), 8, 0, 17, 0, 60),
                log(3L, 2L, LocalDate.of(2025, 4, 3), 8, 0, 18, 0, 60),
                log(4L, 2L, LocalDate.of(2025, 4, 4), 8, 0, 17, 0, 60),
                log(5L, 2L, LocalDate.of(2025, 4, 7), 8, 0, 17, 0, 60),
                log(6L, 2L, LocalDate.of(2025, 4, 8), 8, 0, 19, 0, 60)
        );

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(targetUser));
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                2L, LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(sixLogs);
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(List.of());

        DailyLogListResponse page2 = dailyLogService.getMonthlyDailyLogs("2025-04", 2L, true, 2, 4);

        assertThat(page2.getYearMonth()).isEqualTo("2025-04");
        assertThat(page2.isLocked()).isTrue();
        assertThat(page2.getLockDeadline()).isEqualTo("2025-05-01T23:59:59");
        assertThat(page2.getPagination().getPage()).isEqualTo(2);
        assertThat(page2.getPagination().getSize()).isEqualTo(4);
        assertThat(page2.getPagination().getTotalElements()).isEqualTo(6);
        assertThat(page2.getPagination().getTotalPages()).isEqualTo(2);

        assertThat(page2.getDays()).hasSize(2);
        assertThat(page2.getDays().get(0).getWorkDate()).isEqualTo("2025-04-07");
        assertThat(page2.getDays().get(1).getWorkDate()).isEqualTo("2025-04-08");

        assertThat(page2.getSummary().getWorkingDays()).isEqualTo(6);
        assertThat(page2.getSummary().getTotalRegularMinutes()).isEqualTo(2880);
        assertThat(page2.getSummary().getTotalOvertimeMinutes()).isEqualTo(180);
        assertThat(page2.getSummary().getTotalActualMinutes()).isEqualTo(3060);
    }

    @Test
    void getMonthlyDailyLogs_shouldReturnAllMonthDays_whenRecordedOnlyFalse() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        DailyLog recorded = log(10L, 2L, LocalDate.of(2025, 4, 29), 9, 0, 18, 0, 60);
        Holiday showaDay = Holiday.builder()
                .holidayId(1)
                .holidayDate(LocalDate.of(2025, 4, 29))
                .holidayName("昭和の日")
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                2L, LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(List.of(recorded));
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(List.of(showaDay));

        DailyLogListResponse response = dailyLogService.getMonthlyDailyLogs("2025-04", null, false, 1, null);

        assertThat(response.getDays()).hasSize(30);
        assertThat(response.getPagination().getSize()).isEqualTo(31);
        assertThat(response.getPagination().getTotalElements()).isEqualTo(30);
        assertThat(response.getPagination().getTotalPages()).isEqualTo(1);

        DailyLogItemResponse april1 = response.getDays().get(0);
        assertThat(april1.getWorkDate()).isEqualTo("2025-04-01");
        assertThat(april1.getDayOfWeek()).isEqualTo("TUE");
        assertThat(april1.getDayType()).isEqualTo("WORKDAY");
        assertThat(april1.getDailyId()).isNull();

        DailyLogItemResponse april5 = response.getDays().get(4);
        assertThat(april5.getDayOfWeek()).isEqualTo("SAT");
        assertThat(april5.getDayType()).isEqualTo("WEEKEND");

        DailyLogItemResponse april29 = response.getDays().get(28);
        assertThat(april29.getDayType()).isEqualTo("HOLIDAY");
        assertThat(april29.getHolidayName()).isEqualTo("昭和の日");
        assertThat(april29.getDailyId()).isEqualTo(10L);
        assertThat(april29.getActualMinutes()).isEqualTo(480);
    }

    @Test
    void getMonthlyDailyLogs_shouldCalculateOvernightOvertimeAndNullBreakMinutesCorrectly() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);

        DailyLog overnightLog = DailyLog.builder()
                .dailyId(20L)
                .userId(1L)
                .workDate(LocalDate.of(2025, 4, 10))
                .checkInTime(LocalDateTime.of(2025, 4, 10, 22, 0))
                .checkOutTime(LocalDateTime.of(2025, 4, 11, 7, 0))
                .breakMinutes(60)
                .build();

        DailyLog overtimeLog = log(21L, 1L, LocalDate.of(2025, 4, 11), 8, 10, 18, 30, 60);

        DailyLog nullBreakLog = DailyLog.builder()
                .dailyId(22L)
                .userId(1L)
                .workDate(LocalDate.of(2025, 4, 12))
                .checkInTime(LocalDateTime.of(2025, 4, 12, 9, 0))
                .checkOutTime(LocalDateTime.of(2025, 4, 12, 12, 0))
                .breakMinutes(null)
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                1L, LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30)))
                .thenReturn(List.of(overnightLog, overtimeLog, nullBreakLog));
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(List.of());

        DailyLogListResponse response = dailyLogService.getMonthlyDailyLogs("2025-04", null, true, 1, 10);

        assertThat(response.getDays()).hasSize(3);

        DailyLogItemResponse item1 = response.getDays().get(0);
        assertThat(item1.getCheckInTime()).isEqualTo("22:00");
        assertThat(item1.getCheckOutTime()).isEqualTo("07:00");
        assertThat(item1.getBreakMinutes()).isEqualTo(60);
        assertThat(item1.getRegularMinutes()).isEqualTo(480);
        assertThat(item1.getOvertimeMinutes()).isZero();
        assertThat(item1.getActualMinutes()).isEqualTo(480);

        DailyLogItemResponse item2 = response.getDays().get(1);
        assertThat(item2.getCheckInTime()).isEqualTo("08:10");
        assertThat(item2.getCheckOutTime()).isEqualTo("18:30");
        assertThat(item2.getRegularMinutes()).isEqualTo(480);
        assertThat(item2.getOvertimeMinutes()).isEqualTo(80);
        assertThat(item2.getActualMinutes()).isEqualTo(560);

        DailyLogItemResponse item3 = response.getDays().get(2);
        assertThat(item3.getBreakMinutes()).isZero();
        assertThat(item3.getRegularMinutes()).isEqualTo(180);
        assertThat(item3.getOvertimeMinutes()).isZero();
        assertThat(item3.getActualMinutes()).isEqualTo(180);
    }

    @Test
    void getMonthlyDailyLogs_shouldThrowValidationError_whenMonthOrPaginationInvalid() {
        assertThatThrownBy(() -> dailyLogService.getMonthlyDailyLogs("2025/04", null, true, 1, 10))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });

        assertThatThrownBy(() -> dailyLogService.getMonthlyDailyLogs("2025-04", null, true, 0, 10))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });

        assertThatThrownBy(() -> dailyLogService.getMonthlyDailyLogs("2025-04", null, true, 1, 0))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo("VALIDATION_ERROR");
                });
    }

    private DailyLog log(
            Long dailyId,
            Long userId,
            LocalDate workDate,
            int inHour,
            int inMinute,
            int outHour,
            int outMinute,
            int breakMinutes) {
        return DailyLog.builder()
                .dailyId(dailyId)
                .userId(userId)
                .workDate(workDate)
                .checkInTime(workDate.atTime(inHour, inMinute))
                .checkOutTime(workDate.atTime(outHour, outMinute))
                .breakMinutes(breakMinutes)
                .build();
    }
}
