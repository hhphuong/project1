package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.request.CreateDailyLogRequest;
import com.project.app.dto.request.DailyLogDetailRequest;
import com.project.app.dto.request.UpdateDailyLogRequest;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogItemResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.dto.response.DailyLogSaveResponse;
import com.project.app.dto.response.DailyLogSummaryResponse;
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
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.TaskRepository;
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
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyLogServiceImpl implements DailyLogService {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String COMMON_PROJECT_CODE = "COMMON";
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):(00|10|20|30|40|50)$");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter LOCK_DEADLINE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final int REGULAR_DAILY_LIMIT_MINUTES = 480;
    private static final int MAX_TASK_EFFORT_MINUTES = 1440;
    private static final int MAX_DETAIL_ROWS = 20;
    private static final int LUNCH_START_MINUTES = 12 * 60;
    private static final int LUNCH_END_MINUTES = 13 * 60;
    private static final int MINUTES_PER_DAY = 24 * 60;

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final DailyLogRepository dailyLogRepository;
    private final DailyLogDetailRepository dailyLogDetailRepository;
    private final HolidayRepository holidayRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskRepository taskRepository;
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
                    ErrorCode.VALIDATION_ERROR,
                    "page and size must be greater than or equal to 1");
        }

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Long targetUserId = (userId != null) ? userId : currentUser.userId();

        if (!currentUser.isManager() && !targetUserId.equals(currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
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

        Map<LocalDate, Holiday> holidayMap = holidayRepository
                .findByHolidayDateBetweenAndDeletedAtIsNull(firstDay, lastDay)
                .stream()
                .collect(Collectors.toMap(
                        Holiday::getHolidayDate,
                        h -> h,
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
            Holiday holiday = holidayMap.get(log.getWorkDate());
            DailyLogItemResponse item = dailyLogMapper.toRecordedItem(log, holiday, canEdit);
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

        boolean isLocked = isMonthLocked(parsedWorkDate);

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

    @Override
    @Transactional
    public DailyLogSaveResponse createDailyLog(CreateDailyLogRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        LocalDate workDate = parseWorkDate(request.getWorkDate());

        validateWorkDateAllowed(workDate);

        if (dailyLogRepository.existsByUserIdAndWorkDateAndDeletedAtIsNull(currentUser.userId(), workDate)) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    ErrorCode.DUPLICATE_WORK_DATE,
                    "Attendance log already exists for this date");
        }

        ComputedShift shift = computeAndValidateShift(
                workDate, request.getCheckInTime(), request.getCheckOutTime(), request.getBreakMinutes());

        validateDetails(request.getDetails(), shift.actualMinutes(), currentUser, Set.of());

        DailyLog dailyLog = DailyLog.builder()
                .userId(currentUser.userId())
                .workDate(workDate)
                .checkInTime(shift.checkInDateTime())
                .checkOutTime(shift.checkOutDateTime())
                .breakMinutes(shift.effectiveBreakMinutes())
                .build();

        DailyLog savedLog = dailyLogRepository.save(dailyLog);

        List<DailyLogDetail> detailEntities = request.getDetails().stream()
                .map(d -> DailyLogDetail.builder()
                        .dailyId(savedLog.getDailyId())
                        .project(projectRepository.getReferenceById(d.getProjectId()))
                        .task(taskRepository.getReferenceById(d.getTaskId()))
                        .effortMinutes(d.getEffortMinutes())
                        .build())
                .toList();
        dailyLogDetailRepository.saveAll(detailEntities);

        return DailyLogSaveResponse.builder()
                .dailyId(savedLog.getDailyId())
                .workDate(workDate.toString())
                .regularMinutes(shift.regularMinutes())
                .overtimeMinutes(shift.overtimeMinutes())
                .actualMinutes(shift.actualMinutes())
                .message("Đăng ký chấm công thành công")
                .build();
    }

    @Override
    @Transactional
    public DailyLogSaveResponse updateDailyLog(Long dailyId, UpdateDailyLogRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();

        DailyLog dailyLog = dailyLogRepository.findByDailyIdAndDeletedAtIsNull(dailyId)
                .orElseThrow(() -> new ResourceNotFoundException("DailyLog", "dailyId", dailyId));

        if (!dailyLog.getUserId().equals(currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "You do not have permission to edit another employee's attendance");
        }

        LocalDate workDate = dailyLog.getWorkDate();
        validateWorkDateAllowed(workDate);

        ComputedShift shift = computeAndValidateShift(
                workDate, request.getCheckInTime(), request.getCheckOutTime(), request.getBreakMinutes());

        List<DailyLogDetail> existingDetails = dailyLogDetailRepository
                .findByDailyIdAndDeletedAtIsNullOrderByLogDetailIdAsc(dailyId);
        Set<Long> existingProjectIds = existingDetails.stream()
                .map(d -> d.getProject().getProjectId())
                .collect(Collectors.toSet());

        validateDetails(request.getDetails(), shift.actualMinutes(), currentUser, existingProjectIds);

        dailyLog.setCheckInTime(shift.checkInDateTime());
        dailyLog.setCheckOutTime(shift.checkOutDateTime());
        dailyLog.setBreakMinutes(shift.effectiveBreakMinutes());
        dailyLogRepository.save(dailyLog);

        for (DailyLogDetail existing : existingDetails) {
            existing.softDelete();
        }
        if (!existingDetails.isEmpty()) {
            dailyLogDetailRepository.saveAll(existingDetails);
        }

        List<DailyLogDetail> newDetails = request.getDetails().stream()
                .map(d -> DailyLogDetail.builder()
                        .dailyId(dailyId)
                        .project(projectRepository.getReferenceById(d.getProjectId()))
                        .task(taskRepository.getReferenceById(d.getTaskId()))
                        .effortMinutes(d.getEffortMinutes())
                        .build())
                .toList();
        dailyLogDetailRepository.saveAll(newDetails);

        return DailyLogSaveResponse.builder()
                .dailyId(dailyLog.getDailyId())
                .workDate(workDate.toString())
                .regularMinutes(shift.regularMinutes())
                .overtimeMinutes(shift.overtimeMinutes())
                .actualMinutes(shift.actualMinutes())
                .message("Cập nhật chấm công thành công")
                .build();
    }

    private void validateWorkDateAllowed(LocalDate workDate) {
        LocalDate today = LocalDate.now(APP_ZONE);
        if (workDate.isAfter(today)) {
            throw new BusinessException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorCode.FUTURE_DATE_NOT_ALLOWED,
                    "Cannot register or edit attendance for a future date");
        }
        if (isMonthLocked(workDate)) {
            throw new BusinessException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorCode.MONTH_LOCKED,
                    "Attendance for this month is locked");
        }
    }

    private boolean isMonthLocked(LocalDate workDate) {
        YearMonth yearMonth = YearMonth.from(workDate);
        LocalDateTime lockDeadline = yearMonth.plusMonths(1).atDay(1).atTime(23, 59, 59);
        return LocalDateTime.now(APP_ZONE).isAfter(lockDeadline);
    }

    private ComputedShift computeAndValidateShift(
            LocalDate workDate, String checkInStr, String checkOutStr, Integer breakMinutesInput) {
        LocalTime checkInLocal = parseStep10Time(checkInStr, "checkInTime");
        LocalTime checkOutLocal = parseStep10Time(checkOutStr, "checkOutTime");

        if (breakMinutesInput == null || breakMinutesInput < 0 || breakMinutesInput % 10 != 0) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "breakMinutes is required, must be >= 0 and a multiple of 10");
        }
        int effectiveBreak = breakMinutesInput;

        int checkInMinutes = checkInLocal.getHour() * 60 + checkInLocal.getMinute();
        int checkOutMinutes = checkOutLocal.getHour() * 60 + checkOutLocal.getMinute();
        boolean isOvernight = checkOutMinutes <= checkInMinutes;
        int adjustedCheckOutMinutes = isOvernight ? checkOutMinutes + MINUTES_PER_DAY : checkOutMinutes;

        int actualMinutes = adjustedCheckOutMinutes - checkInMinutes - effectiveBreak;
        if (actualMinutes <= 0) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Actual working duration must be greater than 0");
        }

        int regularMinutes = Math.min(actualMinutes, REGULAR_DAILY_LIMIT_MINUTES);
        int overtimeMinutes = Math.max(actualMinutes - REGULAR_DAILY_LIMIT_MINUTES, 0);

        LocalDateTime checkInDateTime = workDate.atTime(checkInLocal);
        LocalDateTime checkOutDateTime = (isOvernight ? workDate.plusDays(1) : workDate).atTime(checkOutLocal);

        return new ComputedShift(
                checkInDateTime,
                checkOutDateTime,
                effectiveBreak,
                regularMinutes,
                overtimeMinutes,
                actualMinutes);
    }

    private void validateDetails(
            List<DailyLogDetailRequest> details,
            int expectedActualMinutes,
            CurrentUser currentUser,
            Set<Long> allowedExistingProjectIds) {
        if (details == null || details.isEmpty() || details.size() > MAX_DETAIL_ROWS) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "details must contain between 1 and 20 items");
        }

        int totalEffort = 0;
        Set<Long> requestedProjectIds = details.stream()
                .map(DailyLogDetailRequest::getProjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> requestedTaskIds = details.stream()
                .map(DailyLogDetailRequest::getTaskId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (DailyLogDetailRequest item : details) {
            if (item.getProjectId() == null || item.getTaskId() == null || item.getEffortMinutes() == null) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Each detail item requires projectId, taskId, and effortMinutes");
            }
            int effort = item.getEffortMinutes();
            if (effort < 0 || effort > MAX_TASK_EFFORT_MINUTES || effort % 10 != 0) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "effortMinutes must be between 0 and 1440 and a multiple of 10");
            }
            totalEffort += effort;
        }

        if (totalEffort != expectedActualMinutes) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.EFFORT_MISMATCH,
                    "Total task effort (" + totalEffort + " min) does not match actual working time ("
                            + expectedActualMinutes + " min)");
        }

        // Validate projects: active & user is a member, OR preserved from existing record when updating (BR-16)
        Set<Long> memberProjectIds = projectMemberRepository
                .findByIdUserIdAndDeletedAtIsNull(currentUser.userId())
                .stream()
                .map(pm -> pm.getId().getProjectId())
                .collect(Collectors.toSet());
        Map<Long, Project> foundProjects = projectRepository
                .findByProjectIdInAndDeletedAtIsNull(requestedProjectIds)
                .stream()
                .collect(Collectors.toMap(Project::getProjectId, p -> p));

        for (Long projectId : requestedProjectIds) {
            Project project = foundProjects.get(projectId);
            boolean isActiveMemberProject = project != null
                    && Boolean.TRUE.equals(project.getIsActive())
                    && memberProjectIds.contains(projectId);
            boolean isPreservedExistingProject = project != null
                    && allowedExistingProjectIds.contains(projectId);
            if (!isActiveMemberProject && !isPreservedExistingProject) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Invalid or inactive projectId: " + projectId);
            }
        }

        // Validate tasks belong to currentUser's department or common (departmentId IS NULL)
        Map<Long, Task> tasksById = taskRepository.findByTaskIdInAndDeletedAtIsNull(requestedTaskIds)
                .stream()
                .collect(Collectors.toMap(Task::getTaskId, t -> t));

        for (Long taskId : requestedTaskIds) {
            Task task = tasksById.get(taskId);
            if (task == null) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Invalid taskId: " + taskId);
            }
            if (task.getDepartmentId() != null
                    && !task.getDepartmentId().equals(currentUser.departmentId())) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Task " + taskId + " does not belong to user's department");
            }
        }

        // Validate pairing between COMMON project and common tasks (departmentId == null)
        for (DailyLogDetailRequest item : details) {
            Project project = foundProjects.get(item.getProjectId());
            Task task = tasksById.get(item.getTaskId());
            boolean isCommonProject = project != null
                    && COMMON_PROJECT_CODE.equalsIgnoreCase(project.getProjectCode());
            boolean isCommonTask = task != null && task.getDepartmentId() == null;

            if (isCommonProject && !isCommonTask) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Common project only allows common tasks");
            }
            if (!isCommonProject && isCommonTask) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "Common tasks can only be logged under the COMMON project");
            }
        }
    }

    private LocalTime parseStep10Time(String value, String fieldName) {
        if (value == null || !TIME_PATTERN.matcher(value.trim()).matches()) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    fieldName + " must be in HH:mm format with 10-minute increments");
        }
        return LocalTime.parse(value.trim(), TIME_FORMATTER);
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
            Map<LocalDate, Holiday> holidayMap,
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
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid month format. Expected YYYY-MM");
        }
        try {
            return YearMonth.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid month format. Expected YYYY-MM");
        }
    }

    private record ComputedShift(
            LocalDateTime checkInDateTime,
            LocalDateTime checkOutDateTime,
            int effectiveBreakMinutes,
            int regularMinutes,
            int overtimeMinutes,
            int actualMinutes) {
    }
}