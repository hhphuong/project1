package com.project.app.service;

import com.project.app.dto.request.LoginRequest;
import com.project.app.dto.response.LoginResponse;
import com.project.app.dto.response.UserInfoResponse;

public interface AuthService {

    /** API-01: xác thực userName/password (BCrypt), trả accessToken + thông tin user. */
    LoginResponse login(LoginRequest request);

    /** API-03: lấy thông tin user đang đăng nhập (đọc lại từ DB để phát hiện tài khoản đã bị soft-delete). */
    UserInfoResponse getCurrentUser(Long userId);

    /**
     * API-02: đăng xuất. JWT stateless nên BE không lưu hay thu hồi token;
     * token đã được JwtAuthenticationFilter xác thực trước khi vào đây, Client tự xóa token.
     */
    void logout(Long userId);
}
