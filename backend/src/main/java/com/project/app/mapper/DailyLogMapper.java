package com.project.app.mapper;

import com.project.app.dto.response.DailyLogDetailItemResponse;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.DailyLogDetail;
import com.project.app.entity.Project;
import com.project.app.entity.Task;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class DailyLogMapper {

    private static final int REGULAR_DAILY_LIMIT_MINUTES = 480;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    public DailyLogItemResponse toRecordedItem(DailyLog log, String holidayName, boolean canEdit) {
        WorkTimeMetrics metrics = calculateWorkTimeMetrics(log);
        LocalDate workDate = log.getWorkDate();
        return DailyLogItemResponse.builder()
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .dayType(resolveDayType(workDate, holidayName))
                .holidayName(holidayName)
                .dailyId(log.getDailyId())
                .checkInTime(log.getCheckInTime().format(TIME_FORMATTER))
                .checkOutTime(log.getCheckOutTime().format(TIME_FORMATTER))
                .breakMinutes(metrics.safeBreak())
                .regularMinutes(metrics.regularMinutes())
                .overtimeMinutes(metrics.overtimeMinutes())
                .actualMinutes(metrics.actualMinutes())
                .canEdit(canEdit)
                .build();
    }

    public DailyLogItemResponse toEmptyItem(LocalDate workDate, String holidayName, boolean canEdit) {
        return DailyLogItemResponse.builder()
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .dayType(resolveDayType(workDate, holidayName))
                .holidayName(holidayName)
                .dailyId(null)
                .checkInTime(null)
                .checkOutTime(null)
                .breakMinutes(null)
                .regularMinutes(null)
                .overtimeMinutes(null)
                .actualMinutes(null)
                .canEdit(canEdit)
                .build();
    }

    public DailyLogDetailResponse toDetailResponse(
            Long userId,
            String userName,
            String fullname,
            LocalDate workDate,
            boolean isLocked,
            DailyLog log,
            List<DailyLogDetail> details) {
        DailyLogDetailResponse.DailyLogDetailResponseBuilder builder = DailyLogDetailResponse.builder()
                .userId(userId)
                .userName(userName)
                .fullname(fullname)
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .isLocked(isLocked);

        if (log == null) {
            return builder
                    .exists(false)
                    .dailyId(null)
                    .checkInTime(null)
                    .checkOutTime(null)
                    .breakMinutes(null)
                    .regularMinutes(null)
                    .overtimeMinutes(null)
                    .actualMinutes(null)
                    .details(List.of())
                    .build();
        }

        WorkTimeMetrics metrics = calculateWorkTimeMetrics(log);
        List<DailyLogDetailItemResponse> mappedDetails = details == null
                ? List.of()
                : details.stream().map(this::toDetailItem).toList();

        return builder
                .exists(true)
                .dailyId(log.getDailyId())
                .checkInTime(log.getCheckInTime().format(TIME_FORMATTER))
                .checkOutTime(log.getCheckOutTime().format(TIME_FORMATTER))
                .breakMinutes(metrics.safeBreak())
                .regularMinutes(metrics.regularMinutes())
                .overtimeMinutes(metrics.overtimeMinutes())
                .actualMinutes(metrics.actualMinutes())
                .details(mappedDetails)
                .build();
    }

    public DailyLogDetailItemResponse toDetailItem(DailyLogDetail detail) {
        Project project = detail.getProject();
        Task task = detail.getTask();
        return DailyLogDetailItemResponse.builder()
                .logDetailId(detail.getLogDetailId())
                .projectId(project != null ? project.getProjectId() : null)
                .projectCode(project != null ? project.getProjectCode() : null)
                .projectName(project != null ? project.getProjectName() : null)
                .taskId(task != null ? task.getTaskId() : null)
                .taskCode(task != null ? task.getTaskCode() : null)
                .taskName(task != null ? task.getTaskName() : null)
                .effortMinutes(detail.getEffortMinutes() != null ? detail.getEffortMinutes() : 0)
                .build();
    }

    public String toDayOfWeekCode(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "MON";
            case TUESDAY -> "TUE";
            case WEDNESDAY -> "WED";
            case THURSDAY -> "THU";
            case FRIDAY -> "FRI";
            case SATURDAY -> "SAT";
            case SUNDAY -> "SUN";
        };
    }

    public String resolveDayType(LocalDate date, String holidayName) {
        if (holidayName != null) {
            return "HOLIDAY";
        }
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            return "WEEKEND";
        }
        return "WORKDAY";
    }

    private WorkTimeMetrics calculateWorkTimeMetrics(DailyLog log) {
        int safeBreak = log.getBreakMinutes() != null ? log.getBreakMinutes() : 0;
        int shiftMinutes = (int) Duration.between(log.getCheckInTime(), log.getCheckOutTime()).toMinutes();
        int actualMinutes = Math.max(0, shiftMinutes - safeBreak);
        int regularMinutes = Math.min(actualMinutes, REGULAR_DAILY_LIMIT_MINUTES);
        int overtimeMinutes = Math.max(actualMinutes - REGULAR_DAILY_LIMIT_MINUTES, 0);
        return new WorkTimeMetrics(safeBreak, regularMinutes, overtimeMinutes, actualMinutes);
    }

    private record WorkTimeMetrics(
            int safeBreak,
            int regularMinutes,
            int overtimeMinutes,
            int actualMinutes
    ) {
    }
}
