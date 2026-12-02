package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.response.ManHoursItemResponse;
import com.project.app.dto.response.ManHoursSummaryResponse;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.projection.ManHoursAggregationProjection;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ManHoursReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ManHoursReportServiceImpl implements ManHoursReportService {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    public static final String MODE_PROJECT_TASK = "PROJECT_TASK";
    public static final String MODE_DEPARTMENT_TASK = "DEPARTMENT_TASK";
    public static final String MODE_DEPARTMENT_PROJECT = "DEPARTMENT_PROJECT";

    private static final Set<String> VALID_MODES = Set.of(
            MODE_PROJECT_TASK,
            MODE_DEPARTMENT_TASK,
            MODE_DEPARTMENT_PROJECT);

    private final CurrentUserProvider currentUserProvider;
    private final DailyLogDetailRepository dailyLogDetailRepository;

    @Override
    public ManHoursSummaryResponse getManHoursSummary(
            String month,
            Integer departmentId,
            Long userId,
            String mode,
            Integer page,
            Integer size) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        if (!currentUser.isManager()) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "Only managers can access man-hours statistics");
        }

        YearMonth yearMonth = parseYearMonth(month);
        String resolvedMode = resolveMode(mode);
        int resolvedPage = (page == null) ? 1 : page;
        int resolvedSize = (size == null) ? DEFAULT_PAGE_SIZE : size;

        if (resolvedPage < 1 || resolvedSize < 1 || resolvedSize > MAX_PAGE_SIZE) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "page must be >= 1 and size must be between 1 and 100");
        }

        LocalDate startDate = yearMonth.atDay(1);
        LocalDate endDate = yearMonth.atEndOfMonth();

        List<ManHoursAggregationProjection> rows = switch (resolvedMode) {
            case MODE_DEPARTMENT_TASK -> dailyLogDetailRepository
                    .aggregateByDepartmentTask(startDate, endDate, departmentId, userId);
            case MODE_DEPARTMENT_PROJECT -> dailyLogDetailRepository
                    .aggregateByDepartmentProject(startDate, endDate, departmentId, userId);
            default -> dailyLogDetailRepository
                    .aggregateByProjectTask(startDate, endDate, departmentId, userId);
        };

        long grandTotalMinutes = 0L;
        for (ManHoursAggregationProjection row : rows) {
            grandTotalMinutes += (row.getTotalMinutes() != null ? row.getTotalMinutes() : 0L);
        }

        int totalElements = rows.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / resolvedSize);
        int fromIndex = (resolvedPage - 1) * resolvedSize;

        List<ManHoursItemResponse> pagedItems;
        if (fromIndex >= totalElements) {
            pagedItems = List.of();
        } else {
            List<ManHoursAggregationProjection> slice =
                    rows.subList(fromIndex, Math.min(fromIndex + resolvedSize, totalElements));
            pagedItems = new ArrayList<>(slice.size());
            for (ManHoursAggregationProjection row : slice) {
                long mins = row.getTotalMinutes() != null ? row.getTotalMinutes() : 0L;
                pagedItems.add(ManHoursItemResponse.builder()
                        .primaryCode(row.getPrimaryCode())
                        .primaryName(row.getPrimaryName())
                        .secondaryCode(row.getSecondaryCode())
                        .secondaryName(row.getSecondaryName())
                        .totalMinutes(mins)
                        .totalFormatted(formatHoursMinutes(mins))
                        .build());
            }
        }

        PageMeta pagination = PageMeta.builder()
                .page(resolvedPage)
                .size(resolvedSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .build();

        return ManHoursSummaryResponse.builder()
                .yearMonth(yearMonth.toString())
                .mode(resolvedMode)
                .totalMinutes(grandTotalMinutes)
                .totalFormatted(formatHoursMinutes(grandTotalMinutes))
                .items(pagedItems)
                .pagination(pagination)
                .build();
    }

    public static String formatHoursMinutes(long totalMinutes) {
        long safe = Math.max(0L, totalMinutes);
        long hours = safe / 60;
        long minutes = safe % 60;
        return String.format("%02d:%02d", hours, minutes);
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

    private String resolveMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return MODE_PROJECT_TASK;
        }
        String normalized = mode.trim().toUpperCase();
        if (!VALID_MODES.contains(normalized)) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Invalid mode. Expected PROJECT_TASK, DEPARTMENT_TASK, or DEPARTMENT_PROJECT");
        }
        return normalized;
    }
}

