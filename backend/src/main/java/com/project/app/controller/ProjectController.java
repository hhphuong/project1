package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.request.AddProjectMembersRequest;
import com.project.app.dto.request.CreateProjectRequest;
import com.project.app.dto.request.UpdateProjectRequest;
import com.project.app.dto.request.UpdateProjectStatusRequest;
import com.project.app.dto.response.AddProjectMembersResponse;
import com.project.app.dto.response.CreateProjectResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.RemoveProjectMemberResponse;
import com.project.app.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
            @RequestParam(required = false) Boolean memberOnly,
            @RequestParam(required = false) Boolean managedOnly,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.getProjects(
                keyword, isActive, memberOnly, managedOnly, sort, page, size)));
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "API-13: Get project detail and members (POP-02)")
    public ResponseEntity<ApiResponse<ProjectDetailResponse>> getProjectDetail(
            @PathVariable Long projectId) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.getProjectDetail(projectId)));
    }

    @PostMapping
    @Operation(summary = "API-14: Create a new project; creator becomes project manager (POP-04)")
    public ResponseEntity<ApiResponse<CreateProjectResponse>> createProject(
            @Valid @RequestBody CreateProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Project created successfully",
                projectService.createProject(request)));
    }

    @PutMapping("/{projectId}")
    @Operation(summary = "API-18: Edit project name / code (project manager only; code only before work logs exist) (POP-04 edit mode)")
    public ResponseEntity<ApiResponse<CreateProjectResponse>> updateProject(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Project updated successfully",
                projectService.updateProject(projectId, request)));
    }

    @PatchMapping("/{projectId}/status")
    @Operation(summary = "API-19: Close / reopen a project (project manager only) (POP-02)")
    public ResponseEntity<ApiResponse<CreateProjectResponse>> updateProjectStatus(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Project status updated successfully",
                projectService.updateProjectStatus(projectId, request)));
    }

    @PostMapping("/{projectId}/members")
    @Operation(summary = "API-16: Add members to a project (POP-03)")
    public ResponseEntity<ApiResponse<AddProjectMembersResponse>> addMembers(
            @PathVariable Long projectId,
            @Valid @RequestBody AddProjectMembersRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Members added successfully",
                projectService.addMembers(projectId, request)));
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @Operation(summary = "API-17: Remove (soft delete) a member from a project (POP-02)")
    public ResponseEntity<ApiResponse<RemoveProjectMemberResponse>> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Member removed successfully",
                projectService.removeMember(projectId, userId)));
    }
}
