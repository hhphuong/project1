package com.project.app.controller;

import com.project.app.common.response.ApiResponse;
import com.project.app.dto.request.LoginRequest;
import com.project.app.dto.response.LoginResponse;
import com.project.app.dto.response.UserInfoResponse;
import com.project.app.security.UserPrincipal;
import com.project.app.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "SCR-01 Đăng nhập, đăng xuất & phiên làm việc (API-01, API-02, API-03)")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "API-01 Đăng nhập bằng userName/password")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Login successful", authService.login(request)));
    }

    @PostMapping("/logout")
    @Operation(summary = "API-02 Đăng xuất (JWT stateless, Client tự xóa token)")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal UserPrincipal principal) {
        authService.logout(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @GetMapping("/me")
    @Operation(summary = "API-03 Lấy thông tin phiên hiện tại")
    public ResponseEntity<ApiResponse<UserInfoResponse>> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(authService.getCurrentUser(principal.getUserId())));
    }
}
