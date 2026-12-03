package com.project.app.mapper;

import com.project.app.dto.response.DailyLogDetailItemResponse;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.DailyLogDetail;
import com.project.app.entity.Holiday;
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

    public DailyLogItemResponse toRecordedItem(DailyLog log, Holiday holiday, boolean canEdit) {
        String holidayName = holiday != null ? holiday.getHolidayName() : null;
        String holidayType = resolveHolidayType(holiday);
        DailyLogItemResponse item = toRecordedItem(log, holidayName, canEdit);
        item.setHolidayType(holidayType);
        return item;
    }

    public DailyLogItemResponse toRecordedItem(DailyLog log, String holidayName, boolean canEdit) {
        int safeBreak = log.getBreakMinutes() != null ? log.getBreakMinutes() : 0;
        int shiftMinutes = (int) Duration.between(log.getCheckInTime(), log.getCheckOutTime()).toMinutes();
        int actualMinutes = Math.max(0, shiftMinutes - safeBreak);
        int regularMinutes = Math.min(actualMinutes, REGULAR_DAILY_LIMIT_MINUTES);
        int overtimeMinutes = Math.max(actualMinutes - REGULAR_DAILY_LIMIT_MINUTES, 0);

        LocalDate workDate = log.getWorkDate();
        return DailyLogItemResponse.builder()
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .dayType(resolveDayType(workDate, holidayName))
                .holidayName(holidayName)
                .holidayType(holidayName != null ? "NATIONAL" : null)
                .dailyId(log.getDailyId())
                .checkInTime(log.getCheckInTime().format(TIME_FORMATTER))
                .checkOutTime(log.getCheckOutTime().format(TIME_FORMATTER))
                .breakMinutes(safeBreak)
                .regularMinutes(regularMinutes)
                .overtimeMinutes(overtimeMinutes)
                .actualMinutes(actualMinutes)
                .canEdit(canEdit)
                .build();
    }

    public DailyLogItemResponse toEmptyItem(LocalDate workDate, Holiday holiday, boolean canEdit) {
        String holidayName = holiday != null ? holiday.getHolidayName() : null;
        String holidayType = resolveHolidayType(holiday);
        DailyLogItemResponse item = toEmptyItem(workDate, holidayName, canEdit);
        item.setHolidayType(holidayType);
        return item;
    }

    public DailyLogItemResponse toEmptyItem(LocalDate workDate, String holidayName, boolean canEdit) {
        return DailyLogItemResponse.builder()
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .dayType(resolveDayType(workDate, holidayName))
                .holidayName(holidayName)
                .holidayType(holidayName != null ? "NATIONAL" : null)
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

    private String resolveHolidayType(Holiday holiday) {
        if (holiday == null) {
            return null;
        }
        String type = holiday.getHolidayType();
        return (type == null || type.isBlank()) ? "NATIONAL" : type.trim().toUpperCase();
    }

    public DailyLogDetailResponse toDetailResponse(
            Long userId,
            String userName,
            String fullname,
            LocalDate workDate,
            boolean isLocked,
            DailyLog dailyLog,
            List<DailyLogDetail> details) {
        if (dailyLog == null) {
            return DailyLogDetailResponse.builder()
                    .userId(userId)
                    .userName(userName)
                    .fullname(fullname)
                    .workDate(workDate.format(DATE_FORMATTER))
                    .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                    .isLocked(isLocked)
                    .exists(false)
                    .dailyId(null)
                    .details(List.of())
                    .build();
        }

        int safeBreak = dailyLog.getBreakMinutes() != null ? dailyLog.getBreakMinutes() : 0;
        int shiftMinutes = (int) Duration.between(dailyLog.getCheckInTime(), dailyLog.getCheckOutTime()).toMinutes();
        int actualMinutes = Math.max(0, shiftMinutes - safeBreak);
        int regularMinutes = Math.min(actualMinutes, REGULAR_DAILY_LIMIT_MINUTES);
        int overtimeMinutes = Math.max(actualMinutes - REGULAR_DAILY_LIMIT_MINUTES, 0);

        List<DailyLogDetailItemResponse> detailItems = details.stream()
                .map(d -> DailyLogDetailItemResponse.builder()
                        .logDetailId(d.getLogDetailId())
                        .projectId(d.getProject() != null ? d.getProject().getProjectId() : null)
                        .projectCode(d.getProject() != null ? d.getProject().getProjectCode() : null)
                        .projectName(d.getProject() != null ? d.getProject().getProjectName() : null)
                        .taskId(d.getTask() != null ? d.getTask().getTaskId() : null)
                        .taskCode(d.getTask() != null ? d.getTask().getTaskCode() : null)
                        .taskName(d.getTask() != null ? d.getTask().getTaskName() : null)
                        .effortMinutes(d.getEffortMinutes())
                        .build())
                .toList();

        return DailyLogDetailResponse.builder()
                .userId(userId)
                .userName(userName)
                .fullname(fullname)
                .workDate(workDate.format(DATE_FORMATTER))
                .dayOfWeek(toDayOfWeekCode(workDate.getDayOfWeek()))
                .isLocked(isLocked)
                .exists(true)
                .dailyId(dailyLog.getDailyId())
                .checkInTime(dailyLog.getCheckInTime().format(TIME_FORMATTER))
                .checkOutTime(dailyLog.getCheckOutTime().format(TIME_FORMATTER))
                .breakMinutes(safeBreak)
                .regularMinutes(regularMinutes)
                .overtimeMinutes(overtimeMinutes)
                .actualMinutes(actualMinutes)
                .details(detailItems)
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
}
