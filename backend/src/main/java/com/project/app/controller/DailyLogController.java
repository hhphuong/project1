package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.request.CreateDailyLogRequest;
import com.project.app.dto.request.UpdateDailyLogRequest;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.dto.response.DailyLogSaveResponse;
import com.project.app.service.DailyLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/daily-logs")
@RequiredArgsConstructor
@Tag(name = "Daily Logs", description = "Monthly and daily attendance APIs")
public class DailyLogController {

    private final DailyLogService dailyLogService;

    @GetMapping
    @Operation(summary = "API-04: Get monthly daily attendance logs")
    public ResponseEntity<ApiResponse<DailyLogListResponse>> getMonthlyDailyLogs(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "false") boolean recordedOnly,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.ok(
                dailyLogService.getMonthlyDailyLogs(month, userId, recordedOnly, page, size)));
    }

    @GetMapping("/{workDate}")
    @Operation(summary = "API-05: Get daily attendance log detail by workDate (YYYY-MM-DD)")
    public ResponseEntity<ApiResponse<DailyLogDetailResponse>> getDailyLogDetail(
            @PathVariable String workDate,
            @RequestParam(required = false) Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                dailyLogService.getDailyLogDetail(workDate, userId)));
    }

    @PostMapping
    @Operation(summary = "API-07: Create daily attendance log (POP-01)")
    public ResponseEntity<ApiResponse<DailyLogSaveResponse>> createDailyLog(
            @Valid @RequestBody CreateDailyLogRequest request) {
        DailyLogSaveResponse response = dailyLogService.createDailyLog(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(response.getMessage(), response));
    }

    @PutMapping("/{dailyId}")
    @Operation(summary = "API-08: Update daily attendance log (SCR-03)")
    public ResponseEntity<ApiResponse<DailyLogSaveResponse>> updateDailyLog(
            @PathVariable Long dailyId,
            @Valid @RequestBody UpdateDailyLogRequest request) {
        DailyLogSaveResponse response = dailyLogService.updateDailyLog(dailyId, request);
        return ResponseEntity.ok(ApiResponse.ok(response.getMessage(), response));
    }
}
