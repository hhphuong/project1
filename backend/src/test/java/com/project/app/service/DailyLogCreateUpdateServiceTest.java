package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.request.CreateDailyLogRequest;
import com.project.app.dto.request.DailyLogDetailRequest;
import com.project.app.dto.request.UpdateDailyLogRequest;
import com.project.app.dto.response.DailyLogSaveResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.DailyLogDetail;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import com.project.app.entity.Task;
import com.project.app.mapper.DailyLogMapper;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.DailyLogRepository;
import com.project.app.repository.HolidayRepository;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.TaskRepository;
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
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailyLogCreateUpdateServiceTest {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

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
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private ProjectMemberRepository projectMemberRepository;
    @Mock
    private TaskRepository taskRepository;

    @Spy
    private DailyLogMapper dailyLogMapper = new DailyLogMapper();

    @InjectMocks
    private DailyLogServiceImpl dailyLogService;

    private final CurrentUser staff = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);

    private void stubMasterAndSave(Long savedDailyId) {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId()))
                .thenReturn(List.of(ProjectMember.builder().id(new ProjectMemberId(10L, staff.userId())).build()));
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Project.builder().projectId(10L).projectCode("PRJ-01").projectName("Project A").isActive(true).build()));
        when(taskRepository.findByTaskIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Task.builder().taskId(1L).taskCode("01").taskName("Coding").departmentId(1).build()));
        when(dailyLogRepository.save(any(DailyLog.class))).thenAnswer(inv -> {
            DailyLog entity = inv.getArgument(0);
            entity.setDailyId(savedDailyId);
            return entity;
        });
        when(dailyLogDetailRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createDailyLog_case1_normal8Hours_shouldCalculate480RegularAnd0OT() {
        stubMasterAndSave(101L);
        String today = LocalDate.now(APP_ZONE).toString();

        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(480).build()))
                .build());

        assertThat(res.getActualMinutes()).isEqualTo(480);
        assertThat(res.getRegularMinutes()).isEqualTo(480);
        assertThat(res.getOvertimeMinutes()).isZero();
    }

    @Test
    void createDailyLog_case2_overtime_shouldCalculate480RegularAnd150OT() {
        stubMasterAndSave(102L);
        String today = LocalDate.now(APP_ZONE).toString();

        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("20:30")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(630).build()))
                .build());

        assertThat(res.getActualMinutes()).isEqualTo(630);
        assertThat(res.getRegularMinutes()).isEqualTo(480);
        assertThat(res.getOvertimeMinutes()).isEqualTo(150);
    }

    @Test
    void createDailyLog_case3_under8Hours_shouldCalculate300RegularAnd0OT() {
        stubMasterAndSave(103L);
        String today = LocalDate.now(APP_ZONE).toString();

        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("15:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(300).build()))
                .build());

        assertThat(res.getActualMinutes()).isEqualTo(300);
        assertThat(res.getRegularMinutes()).isEqualTo(300);
        assertThat(res.getOvertimeMinutes()).isZero();
    }

    @Test
    void createDailyLog_case4_overnightShift_shouldAdd24Hours() {
        stubMasterAndSave(104L);
        String today = LocalDate.now(APP_ZONE).toString();

        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("22:00")
                .checkOutTime("02:00")
                .breakMinutes(0)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(240).build()))
                .build());

        assertThat(res.getActualMinutes()).isEqualTo(240);
        assertThat(res.getRegularMinutes()).isEqualTo(240);
        assertThat(res.getOvertimeMinutes()).isZero();
    }

    @Test
    void createDailyLog_case5_halfDayWithZeroBreak_shouldCalculate180Minutes() {
        stubMasterAndSave(105L);
        String today = LocalDate.now(APP_ZONE).toString();

        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("12:00")
                .breakMinutes(0)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(180).build()))
                .build());

        assertThat(res.getActualMinutes()).isEqualTo(180);
        assertThat(res.getRegularMinutes()).isEqualTo(180);
        assertThat(res.getOvertimeMinutes()).isZero();
    }

    @Test
    void createDailyLog_case6_effortMismatch_shouldThrow400EffortMismatch() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        String today = LocalDate.now(APP_ZONE).toString();

        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(420).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.EFFORT_MISMATCH);
                });
    }

    @Test
    void createDailyLog_case7_zeroOrOver20Details_shouldThrow400ValidationError() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        String today = LocalDate.now(APP_ZONE).toString();

        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of())
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });

        List<DailyLogDetailRequest> twentyOne = Collections.nCopies(
                21, DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(20).build());

        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(twentyOne)
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }

    @Test
    void createDailyLog_case8_futureDateAndLockedMonth_shouldThrow422() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        String tomorrow = LocalDate.now(APP_ZONE).plusDays(1).toString();

        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(tomorrow)
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(480).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.FUTURE_DATE_NOT_ALLOWED);
                });

        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate("2025-04-10")
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(480).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.MONTH_LOCKED);
                });
    }

    @Test
    void updateDailyLog_shouldThrow403_whenEditingAnotherUsersLog() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        DailyLog otherUsersLog = DailyLog.builder()
                .dailyId(55L)
                .userId(99L)
                .workDate(LocalDate.now(APP_ZONE))
                .build();
        when(dailyLogRepository.findByDailyIdAndDeletedAtIsNull(55L)).thenReturn(Optional.of(otherUsersLog));

        assertThatThrownBy(() -> dailyLogService.updateDailyLog(55L, UpdateDailyLogRequest.builder()
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(1L).effortMinutes(480).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
    }

    @Test
    void createDailyLog_commonProjectWithCommonTask_shouldSucceed() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId()))
                .thenReturn(List.of(ProjectMember.builder().id(new ProjectMemberId(99L, staff.userId())).build()));
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Project.builder().projectId(99L).projectCode("COMMON").projectName("社内共通").isActive(true).build()));
        when(taskRepository.findByTaskIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Task.builder().taskId(91L).taskCode("91").taskName("朝礼").departmentId(null).build()));
        when(dailyLogRepository.save(any(DailyLog.class))).thenAnswer(inv -> {
            DailyLog entity = inv.getArgument(0);
            entity.setDailyId(110L);
            return entity;
        });
        when(dailyLogDetailRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        String today = LocalDate.now(APP_ZONE).toString();
        DailyLogSaveResponse res = dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("10:00")
                .breakMinutes(0)
                .details(List.of(DailyLogDetailRequest.builder().projectId(99L).taskId(91L).effortMinutes(60).build()))
                .build());

        assertThat(res.getDailyId()).isEqualTo(110L);
        assertThat(res.getActualMinutes()).isEqualTo(60);
    }

    @Test
    void createDailyLog_normalProjectWithCommonTask_shouldThrow400ValidationError() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId()))
                .thenReturn(List.of(ProjectMember.builder().id(new ProjectMemberId(10L, staff.userId())).build()));
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Project.builder().projectId(10L).projectCode("KK005").projectName("NHK").isActive(true).build()));
        when(taskRepository.findByTaskIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Task.builder().taskId(91L).taskCode("91").taskName("朝礼").departmentId(null).build()));

        String today = LocalDate.now(APP_ZONE).toString();
        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("10:00")
                .breakMinutes(0)
                .details(List.of(DailyLogDetailRequest.builder().projectId(10L).taskId(91L).effortMinutes(60).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }

    @Test
    void createDailyLog_commonProjectWithDepartmentTask_shouldThrow400ValidationError() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        when(dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(any(), any())).thenReturn(false);
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId()))
                .thenReturn(List.of(ProjectMember.builder().id(new ProjectMemberId(99L, staff.userId())).build()));
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Project.builder().projectId(99L).projectCode("COMMON").projectName("社内共通").isActive(true).build()));
        when(taskRepository.findByTaskIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Task.builder().taskId(1L).taskCode("10").taskName("要件確認・設計").departmentId(1).build()));

        String today = LocalDate.now(APP_ZONE).toString();
        assertThatThrownBy(() -> dailyLogService.createDailyLog(CreateDailyLogRequest.builder()
                .workDate(today)
                .checkInTime("09:00")
                .checkOutTime("10:00")
                .breakMinutes(0)
                .details(List.of(DailyLogDetailRequest.builder().projectId(99L).taskId(1L).effortMinutes(60).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }

    @Test
    void updateDailyLog_preservingRemovedOrInactiveExistingProject_shouldSucceed() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        LocalDate today = LocalDate.now(APP_ZONE);
        DailyLog existingLog = DailyLog.builder()
                .dailyId(70L)
                .userId(staff.userId())
                .workDate(today)
                .build();
        Project removedProject = Project.builder()
                .projectId(50L)
                .projectCode("OLD-PRJ")
                .projectName("Old Project")
                .isActive(false)
                .build();
        DailyLogDetail existingDetail = DailyLogDetail.builder()
                .logDetailId(701L)
                .dailyId(70L)
                .project(removedProject)
                .effortMinutes(480)
                .build();

        when(dailyLogRepository.findByDailyIdAndDeletedAtIsNull(70L)).thenReturn(Optional.of(existingLog));
        when(dailyLogDetailRepository.findByDailyIdAndDeletedAtIsNullOrderByLogDetailIdAsc(70L))
                .thenReturn(List.of(existingDetail));
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId())).thenReturn(List.of());
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(removedProject));
        when(taskRepository.findByTaskIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(Task.builder().taskId(1L).taskCode("10").taskName("Design").departmentId(1).build()));
        when(dailyLogRepository.save(any(DailyLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dailyLogDetailRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        DailyLogSaveResponse res = dailyLogService.updateDailyLog(70L, UpdateDailyLogRequest.builder()
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(50L).taskId(1L).effortMinutes(480).build()))
                .build());

        assertThat(res.getDailyId()).isEqualTo(70L);
        assertThat(res.getActualMinutes()).isEqualTo(480);
    }

    @Test
    void updateDailyLog_addingNewRemovedProjectNotInExistingRecord_shouldThrow400ValidationError() {
        when(currentUserProvider.getCurrentUser()).thenReturn(staff);
        LocalDate today = LocalDate.now(APP_ZONE);
        DailyLog existingLog = DailyLog.builder()
                .dailyId(71L)
                .userId(staff.userId())
                .workDate(today)
                .build();
        Project originalProject = Project.builder()
                .projectId(10L)
                .projectCode("PRJ-01")
                .projectName("Project A")
                .isActive(true)
                .build();
        Project removedOtherProject = Project.builder()
                .projectId(50L)
                .projectCode("OLD-PRJ")
                .projectName("Old Project")
                .isActive(true)
                .build();
        DailyLogDetail existingDetail = DailyLogDetail.builder()
                .logDetailId(711L)
                .dailyId(71L)
                .project(originalProject)
                .effortMinutes(480)
                .build();

        when(dailyLogRepository.findByDailyIdAndDeletedAtIsNull(71L)).thenReturn(Optional.of(existingLog));
        when(dailyLogDetailRepository.findByDailyIdAndDeletedAtIsNullOrderByLogDetailIdAsc(71L))
                .thenReturn(List.of(existingDetail));
        when(projectMemberRepository.findByIdUserIdAndDeletedAtIsNull(staff.userId()))
                .thenReturn(List.of(ProjectMember.builder().id(new ProjectMemberId(10L, staff.userId())).build()));
        when(projectRepository.findByProjectIdInAndDeletedAtIsNull(anyCollection()))
                .thenReturn(List.of(removedOtherProject));

        assertThatThrownBy(() -> dailyLogService.updateDailyLog(71L, UpdateDailyLogRequest.builder()
                .checkInTime("09:00")
                .checkOutTime("18:00")
                .breakMinutes(60)
                .details(List.of(DailyLogDetailRequest.builder().projectId(50L).taskId(1L).effortMinutes(480).build()))
                .build()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }
}
