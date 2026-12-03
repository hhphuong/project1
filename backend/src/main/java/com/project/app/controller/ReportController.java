package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.ReportFilterResponse;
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

    // TODO(SCR-01): uncomment after JWT filter is merged
    // @PreAuthorize("hasRole('MANAGER')")
    @GetMapping("/filters")
    @Operation(summary = "Get department and active employee filter options")
    public ResponseEntity<ApiResponse<ReportFilterResponse>> getFilters(
            @RequestParam(required = false) Integer departmentId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(
                ApiResponse.ok(reportFilterService.getFilters(departmentId, userId, keyword)));
    }
}
