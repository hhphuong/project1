package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Project list, detail and member APIs")
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    @Operation(summary = "API-12: Get project list with pagination and name search (SCR-04)")
    public ResponseEntity<ApiResponse<ProjectListResponse>> getProjects(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.ok(
                projectService.getProjects(keyword, isActive, page, size)));
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "API-13: Get project detail and members (POP-02)")
    public ResponseEntity<ApiResponse<ProjectDetailResponse>> getProjectDetail(
            @PathVariable Long projectId) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.getProjectDetail(projectId)));
    }
}
