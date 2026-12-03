package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.DailyLogDetail;
import com.project.app.entity.Holiday;
import com.project.app.entity.Project;
import com.project.app.entity.Task;
import com.project.app.entity.User;
import com.project.app.mapper.DailyLogMapper;
import com.project.app.repository.DailyLogDetailRepository;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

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
    private DailyLogDetailRepository dailyLogDetailRepository;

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

    @Test
    void getDailyLogDetail_shouldReturnDetailAndOrderedTasks_whenManagerViewsAnotherUser() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        User targetUser = User.builder()
                .userId(2L)
                .userName("yamada.taro")
                .fullname("山田 太郎")
                .departmentId(1)
                .role("staff")
                .build();
        LocalDate workDate = LocalDate.of(2025, 4, 2);
        DailyLog dailyLog = log(102L, 2L, workDate, 8, 10, 18, 30, 60);

        Project project = Project.builder()
                .projectId(1L)
                .projectCode("PRJ-001")
                .projectName("Project A")
                .build();
        Task coding = Task.builder().taskId(1L).taskCode("01").taskName("Coding").build();
        Task testing = Task.builder().taskId(2L).taskCode("02").taskName("Testing").build();

        DailyLogDetail d1 = DailyLogDetail.builder()
                .logDetailId(501L)
                .dailyId(102L)
                .project(project)
                .task(coding)
                .effortMinutes(300)
                .build();
        DailyLogDetail d2 = DailyLogDetail.builder()
                .logDetailId(502L)
                .dailyId(102L)
                .project(project)
                .task(testing)
                .effortMinutes(260)
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(targetUser));
        when(dailyLogRepository.findByUserIdAndWorkDateAndDeletedAtIsNull(2L, workDate))
                .thenReturn(Optional.of(dailyLog));
        when(dailyLogDetailRepository.findActiveDetailsWithProjectAndTask(102L))
                .thenReturn(List.of(d1, d2));

        DailyLogDetailResponse response = dailyLogService.getDailyLogDetail("2025-04-02", 2L);

        assertThat(response.getUserId()).isEqualTo(2L);
        assertThat(response.getUserName()).isEqualTo("yamada.taro");
        assertThat(response.getFullname()).isEqualTo("山田 太郎");
        assertThat(response.getWorkDate()).isEqualTo("2025-04-02");
        assertThat(response.getDayOfWeek()).isEqualTo("WED");
        assertThat(response.isLocked()).isTrue();
        assertThat(response.isExists()).isTrue();
        assertThat(response.getDailyId()).isEqualTo(102L);
        assertThat(response.getCheckInTime()).isEqualTo("08:10");
        assertThat(response.getCheckOutTime()).isEqualTo("18:30");
        assertThat(response.getBreakMinutes()).isEqualTo(60);
        assertThat(response.getRegularMinutes()).isEqualTo(480);
        assertThat(response.getOvertimeMinutes()).isEqualTo(80);
        assertThat(response.getActualMinutes()).isEqualTo(560);
        assertThat(response.getDetails()).hasSize(2);
        assertThat(response.getDetails().get(0).getLogDetailId()).isEqualTo(501L);
        assertThat(response.getDetails().get(0).getProjectName()).isEqualTo("Project A");
        assertThat(response.getDetails().get(0).getTaskName()).isEqualTo("Coding");
        assertThat(response.getDetails().get(0).getEffortMinutes()).isEqualTo(300);
        assertThat(response.getDetails().get(1).getLogDetailId()).isEqualTo(502L);
        assertThat(response.getDetails().get(1).getTaskName()).isEqualTo("Testing");
    }

    @Test
    void getDailyLogDetail_shouldCalculateOvernightShiftCorrectly() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        LocalDate workDate = LocalDate.of(2025, 4, 10);
        DailyLog overnightLog = DailyLog.builder()
                .dailyId(200L)
                .userId(1L)
                .workDate(workDate)
                .checkInTime(LocalDateTime.of(2025, 4, 10, 22, 0))
                .checkOutTime(LocalDateTime.of(2025, 4, 11, 7, 30))
                .breakMinutes(60)
                .build();

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(dailyLogRepository.findByUserIdAndWorkDateAndDeletedAtIsNull(1L, workDate))
                .thenReturn(Optional.of(overnightLog));
        when(dailyLogDetailRepository.findActiveDetailsWithProjectAndTask(200L))
                .thenReturn(List.of());

        DailyLogDetailResponse response = dailyLogService.getDailyLogDetail("2025-04-10", null);

        assertThat(response.isExists()).isTrue();
        assertThat(response.getCheckInTime()).isEqualTo("22:00");
        assertThat(response.getCheckOutTime()).isEqualTo("07:30");
        assertThat(response.getRegularMinutes()).isEqualTo(480);
        assertThat(response.getOvertimeMinutes()).isEqualTo(30);
        assertThat(response.getActualMinutes()).isEqualTo(510);
    }

    @Test
    void getDailyLogDetail_shouldReturnExistsFalse_whenNoLogFoundForDate() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        User targetUser = User.builder()
                .userId(2L)
                .userName("yamada.taro")
                .fullname("山田 太郎")
                .departmentId(1)
                .role("staff")
                .build();
        LocalDate workDate = LocalDate.of(2025, 4, 3);

        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(targetUser));
        when(dailyLogRepository.findByUserIdAndWorkDateAndDeletedAtIsNull(2L, workDate))
                .thenReturn(Optional.empty());

        DailyLogDetailResponse response = dailyLogService.getDailyLogDetail("2025-04-03", 2L);

        assertThat(response.getUserId()).isEqualTo(2L);
        assertThat(response.getUserName()).isEqualTo("yamada.taro");
        assertThat(response.getFullname()).isEqualTo("山田 太郎");
        assertThat(response.getWorkDate()).isEqualTo("2025-04-03");
        assertThat(response.getDayOfWeek()).isEqualTo("THU");
        assertThat(response.isLocked()).isTrue();
        assertThat(response.isExists()).isFalse();
        assertThat(response.getDailyId()).isNull();
        assertThat(response.getCheckInTime()).isNull();
        assertThat(response.getDetails()).isEmpty();
        verifyNoInteractions(dailyLogDetailRepository);
    }

    @Test
    void getDailyLogDetail_shouldAllowStaffOwnDayAndRejectOtherUser() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        LocalDate workDate = LocalDate.of(2025, 4, 2);
        DailyLog ownLog = log(105L, 2L, workDate, 9, 0, 18, 0, 60);

        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.findByUserIdAndWorkDateAndDeletedAtIsNull(2L, workDate))
                .thenReturn(Optional.of(ownLog));
        when(dailyLogDetailRepository.findActiveDetailsWithProjectAndTask(105L))
                .thenReturn(List.of());

        DailyLogDetailResponse ownResponse = dailyLogService.getDailyLogDetail("2025-04-02", null);
        assertThat(ownResponse.isExists()).isTrue();
        assertThat(ownResponse.getUserId()).isEqualTo(2L);
        assertThat(ownResponse.getActualMinutes()).isEqualTo(480);

        assertThatThrownBy(() -> dailyLogService.getDailyLogDetail("2025-04-02", 1L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
    }

    @Test
    void getDailyLogDetail_shouldThrowResourceNotFound_whenManagerRequestsMissingUser() {
        CurrentUser manager = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);
        when(currentUserProvider.getCurrentUser()).thenReturn(manager);
        when(userRepository.findByUserIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dailyLogService.getDailyLogDetail("2025-04-02", 999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with userId : '999'");
    }

    @Test
    void getDailyLogDetail_shouldThrowValidationError_whenWorkDateFormatInvalid() {
        assertThatThrownBy(() -> dailyLogService.getDailyLogDetail("2025/04/02", 2L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });

        assertThatThrownBy(() -> dailyLogService.getDailyLogDetail("invalid", 2L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }

    @Test
    void getMonthlyDailyLogs_shouldSetCanEditTrueForUnlockedOwnMonthAndFalseForLockedMonth() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        YearMonth currentMonth = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate currentWorkDate = currentMonth.atDay(1);

        DailyLog unlockedLog = log(30L, 2L, currentWorkDate, 9, 0, 18, 0, 60);
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                2L, currentMonth.atDay(1), currentMonth.atEndOfMonth())).thenReturn(List.of(unlockedLog));
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                currentMonth.atDay(1), currentMonth.atEndOfMonth())).thenReturn(List.of());

        DailyLogListResponse unlockedResponse = dailyLogService.getMonthlyDailyLogs(
                currentMonth.toString(), null, true, 1, 10);

        assertThat(unlockedResponse.isLocked()).isFalse();
        assertThat(unlockedResponse.getDays()).hasSize(1);
        assertThat(unlockedResponse.getDays().get(0).isCanEdit()).isTrue();

        YearMonth lockedMonth = YearMonth.of(2025, 1);
        DailyLog lockedLog = log(31L, 2L, lockedMonth.atDay(5), 9, 0, 18, 0, 60);
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                2L, lockedMonth.atDay(1), lockedMonth.atEndOfMonth())).thenReturn(List.of(lockedLog));
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                lockedMonth.atDay(1), lockedMonth.atEndOfMonth())).thenReturn(List.of());

        DailyLogListResponse lockedResponse = dailyLogService.getMonthlyDailyLogs(
                lockedMonth.toString(), null, true, 1, 10);

        assertThat(lockedResponse.isLocked()).isTrue();
        assertThat(lockedResponse.getDays()).hasSize(1);
        assertThat(lockedResponse.getDays().get(0).isCanEdit()).isFalse();
    }

    @Test
    void getMonthlyDailyLogs_shouldPaginate15RecordsWithSize10AndKeepFullMonthSummary() {
        CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
        List<DailyLog> fifteenLogs = IntStream.rangeClosed(1, 15)
                .mapToObj(day -> log((long) day, 2L, LocalDate.of(2025, 4, day), 9, 0, 18, 0, 60))
                .toList();

        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                2L, LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(fifteenLogs);
        when(holidayRepository.findByHolidayDateBetweenAndDeletedAtIsNull(
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30))).thenReturn(List.of());

        DailyLogListResponse page1 = dailyLogService.getMonthlyDailyLogs("2025-04", null, true, 1, 10);
        DailyLogListResponse page2 = dailyLogService.getMonthlyDailyLogs("2025-04", null, true, 2, 10);

        assertThat(page1.getDays()).hasSize(10);
        assertThat(page2.getDays()).hasSize(5);
        assertThat(page1.getPagination().getTotalElements()).isEqualTo(15);
        assertThat(page1.getPagination().getTotalPages()).isEqualTo(2);
        assertThat(page1.getSummary().getWorkingDays()).isEqualTo(15);
        assertThat(page2.getSummary().getWorkingDays()).isEqualTo(15);
        assertThat(page1.getSummary().getTotalActualMinutes()).isEqualTo(7200);
        assertThat(page2.getSummary().getTotalActualMinutes()).isEqualTo(7200);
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
