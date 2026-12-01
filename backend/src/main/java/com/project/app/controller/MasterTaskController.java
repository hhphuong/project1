package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.MasterTaskListResponse;
import com.project.app.service.MasterTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/master")
@RequiredArgsConstructor
@Tag(name = "Master Data", description = "Master data APIs (tasks)")
public class MasterTaskController {

    private final MasterTaskService masterTaskService;

    @GetMapping("/tasks")
    @Operation(summary = "Get tasks by department including company-wide common tasks")
    public ResponseEntity<ApiResponse<MasterTaskListResponse>> getTasks(
            @RequestParam(required = false) Integer departmentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                masterTaskService.getTasksByDepartment(departmentId)));
    }
}
