package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.dto.response.DailyLogSummaryResponse;
import com.project.app.entity.DailyLog;
import com.project.app.entity.DailyLogDetail;
import com.project.app.entity.Holiday;
import com.project.app.entity.User;
import com.project.app.mapper.DailyLogMapper;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.DailyLogRepository;
import com.project.app.repository.HolidayRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.DailyLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyLogServiceImpl implements DailyLogService {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final DateTimeFormatter LOCK_DEADLINE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final DailyLogRepository dailyLogRepository;
    private final DailyLogDetailRepository dailyLogDetailRepository;
    private final HolidayRepository holidayRepository;
    private final DailyLogMapper dailyLogMapper;

    @Override
    public DailyLogListResponse getMonthlyDailyLogs(
            String month,
            Long userId,
            boolean recordedOnly,
            Integer page,
            Integer size) {
        YearMonth yearMonth = parseYearMonth(month);
        int resolvedPage = (page == null) ? 1 : page;
        int resolvedSize = (size == null) ? (recordedOnly ? 10 : 31) : size;
        if (resolvedPage < 1 || resolvedSize < 1) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_ERROR",
                    "page and size must be greater than or equal to 1");
        }

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Long targetUserId = (userId != null) ? userId : currentUser.userId();

        if (!currentUser.isManager() && !targetUserId.equals(currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_ACCESS",
                    "You do not have permission to view another employee's attendance");
        }

        if (currentUser.isManager() && userId != null) {
            userRepository.findByUserIdAndDeletedAtIsNull(targetUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "userId", targetUserId));
        }

        LocalDate firstDay = yearMonth.atDay(1);
        LocalDate lastDay = yearMonth.atEndOfMonth();

        List<DailyLog> logs = dailyLogRepository
                .findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
                        targetUserId, firstDay, lastDay);

        Map<LocalDate, String> holidayMap = holidayRepository
                .findByHolidayDateBetweenAndDeletedAtIsNull(firstDay, lastDay)
                .stream()
                .collect(Collectors.toMap(
                        Holiday::getHolidayDate,
                        Holiday::getHolidayName,
                        (existing, replacement) -> existing));

        LocalDateTime lockDeadline = yearMonth.plusMonths(1).atDay(1).atTime(23, 59, 59);
        boolean isLocked = LocalDateTime.now(APP_ZONE).isAfter(lockDeadline);
        boolean canEdit = !isLocked && targetUserId.equals(currentUser.userId());

        List<DailyLogItemResponse> recordedItems = new ArrayList<>(logs.size());
        Map<LocalDate, DailyLogItemResponse> recordedByDate = new LinkedHashMap<>();
        int totalRegularMinutes = 0;
        int totalOvertimeMinutes = 0;
        int totalActualMinutes = 0;

        for (DailyLog log : logs) {
            String holidayName = holidayMap.get(log.getWorkDate());
            DailyLogItemResponse item = dailyLogMapper.toRecordedItem(log, holidayName, canEdit);
            recordedItems.add(item);
            recordedByDate.put(log.getWorkDate(), item);

            totalRegularMinutes += item.getRegularMinutes();
            totalOvertimeMinutes += item.getOvertimeMinutes();
            totalActualMinutes += item.getActualMinutes();
        }

        DailyLogSummaryResponse summary = DailyLogSummaryResponse.builder()
                .workingDays(recordedItems.size())
                .totalRegularMinutes(totalRegularMinutes)
                .totalOvertimeMinutes(totalOvertimeMinutes)
                .totalActualMinutes(totalActualMinutes)
                .build();

        List<DailyLogItemResponse> allItems = recordedOnly
                ? recordedItems
                : buildFullMonthItems(yearMonth, holidayMap, recordedByDate, canEdit);

        int totalElements = allItems.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / resolvedSize);
        int fromIndex = (resolvedPage - 1) * resolvedSize;
        List<DailyLogItemResponse> pagedDays = fromIndex >= totalElements
                ? List.of()
                : new ArrayList<>(allItems.subList(
                        fromIndex,
                        Math.min(fromIndex + resolvedSize, totalElements)));

        PageMeta pagination = PageMeta.builder()
                .page(resolvedPage)
                .size(resolvedSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .build();

        return DailyLogListResponse.builder()
                .yearMonth(yearMonth.toString())
                .isLocked(isLocked)
                .lockDeadline(lockDeadline.format(LOCK_DEADLINE_FORMATTER))
                .summary(summary)
                .days(pagedDays)
                .pagination(pagination)
                .build();
    }

    @Override
    public DailyLogDetailResponse getDailyLogDetail(String workDate, Long userId) {
        LocalDate parsedWorkDate = parseWorkDate(workDate);

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Long targetUserId = (userId != null) ? userId : currentUser.userId();

        if (!currentUser.isManager() && !targetUserId.equals(currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "You do not have permission to view another employee's attendance");
        }

        String targetUserName;
        String targetFullname;
        if (targetUserId.equals(currentUser.userId())) {
            targetUserName = currentUser.userName();
            targetFullname = currentUser.fullname();
        } else {
            User targetUser = userRepository.findByUserIdAndDeletedAtIsNull(targetUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "userId", targetUserId));
            targetUserName = targetUser.getUserName();
            targetFullname = targetUser.getFullname();
        }

        YearMonth yearMonth = YearMonth.from(parsedWorkDate);
        LocalDateTime lockDeadline = yearMonth.plusMonths(1).atDay(1).atTime(23, 59, 59);
        boolean isLocked = LocalDateTime.now(APP_ZONE).isAfter(lockDeadline);

        DailyLog dailyLog = dailyLogRepository
                .findByUserIdAndWorkDateAndDeletedAtIsNull(targetUserId, parsedWorkDate)
                .orElse(null);

        List<DailyLogDetail> details = dailyLog != null
                ? dailyLogDetailRepository.findActiveDetailsWithProjectAndTask(dailyLog.getDailyId())
                : List.of();

        return dailyLogMapper.toDetailResponse(
                targetUserId,
                targetUserName,
                targetFullname,
                parsedWorkDate,
                isLocked,
                dailyLog,
                details);
    }

    private LocalDate parseWorkDate(String workDate) {
        if (workDate == null || workDate.isBlank()) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid workDate format. Expected YYYY-MM-DD");
        }
        String trimmed = workDate.trim();
        if (!DATE_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid workDate format. Expected YYYY-MM-DD");
        }
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid workDate format. Expected YYYY-MM-DD");
        }
    }

    private List<DailyLogItemResponse> buildFullMonthItems(
            YearMonth yearMonth,
            Map<LocalDate, String> holidayMap,
            Map<LocalDate, DailyLogItemResponse> recordedByDate,
            boolean canEdit) {
        int daysInMonth = yearMonth.lengthOfMonth();
        List<DailyLogItemResponse> items = new ArrayList<>(daysInMonth);
        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date = yearMonth.atDay(day);
            DailyLogItemResponse existing = recordedByDate.get(date);
            if (existing != null) {
                items.add(existing);
            } else {
                items.add(dailyLogMapper.toEmptyItem(date, holidayMap.get(date), canEdit));
            }
        }
        return items;
    }

    private YearMonth parseYearMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now(APP_ZONE);
        }
        String trimmed = month.trim();
        if (!MONTH_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_ERROR",
                    "Invalid month format. Expected YYYY-MM");
        }
        try {
            return YearMonth.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_ERROR",
                    "Invalid month format. Expected YYYY-MM");
        }
    }
}
