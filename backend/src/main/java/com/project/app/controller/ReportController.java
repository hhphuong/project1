package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.ManHoursSummaryResponse;
import com.project.app.dto.response.ReportFilterResponse;
import com.project.app.service.ManHoursReportService;
import com.project.app.service.ReportFilterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Man-hours & filter APIs")
public class ReportController {

    private final ReportFilterService reportFilterService;
    private final ManHoursReportService manHoursReportService;

    @GetMapping("/filters")
    @Operation(summary = "API-09: Get department and active employee filter options (MANAGER only)")
    public ResponseEntity<ApiResponse<ReportFilterResponse>> getFilters(
            @RequestParam(required = false) Integer departmentId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(
                ApiResponse.ok(reportFilterService.getFilters(departmentId, userId, keyword)));
    }

    @GetMapping("/man-hours")
    @Operation(summary = "API-10: Get man-hours aggregation statistics (SCR-06, MANAGER only)")
    public ResponseEntity<ApiResponse<ManHoursSummaryResponse>> getManHours(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) Integer departmentId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false, defaultValue = "PROJECT_TASK") String mode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        return ResponseEntity.ok(ApiResponse.ok(
                manHoursReportService.getManHoursSummary(month, departmentId, userId, mode, page, size)));
    }
}
