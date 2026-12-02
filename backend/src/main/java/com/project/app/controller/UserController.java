package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.response.SelectableUserListResponse;
import com.project.app.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User selection APIs")
public class UserController {

    private final UserService userService;

    @GetMapping("/selectable")
    @Operation(summary = "API-15: Search users that can be added to a project (POP-03)")
    public ResponseEntity<ApiResponse<SelectableUserListResponse>> getSelectableUsers(
            @RequestParam(required = false) Long excludeProjectId,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(ApiResponse.ok(
                userService.getSelectableUsers(excludeProjectId, keyword)));
    }
}
