package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.request.LoginRequest;
import com.project.app.dto.response.LoginResponse;
import com.project.app.dto.response.UserInfoResponse;
import com.project.app.entity.User;
import com.project.app.mapper.AuthMapper;
import com.project.app.repository.UserRepository;
import com.project.app.security.JwtTokenProvider;
import com.project.app.security.Role;
import com.project.app.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    static final String INVALID_CREDENTIALS_MESSAGE = "アカウントまたはパスワードが正しくありません";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthMapper authMapper;

    @Override
    public LoginResponse login(LoginRequest request) {
        // Chỉ bỏ khoảng trắng 2 đầu; khoảng trắng ở giữa (VD: 'sato kenji') được giữ nguyên.
        String userName = request.getUserName().strip();

        User user = userRepository.findActiveByUserName(userName)
                .orElseThrow(this::invalidCredentials);

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw invalidCredentials();
        }

        Role role = Role.from(user.getRole()).orElseThrow(() -> {
            log.warn("User id={} has unsupported role value '{}'", user.getUserId(), user.getRole());
            return invalidCredentials();
        });

        String token = jwtTokenProvider.generateToken(user.getUserId(), user.getUserName(), role);
        return authMapper.toLoginResponse(token, authMapper.toUserInfo(user, role));
    }

    @Override
    public UserInfoResponse getCurrentUser(Long userId) {
        User user = userRepository.findActiveById(userId)
                .orElseThrow(this::unauthorized);
        Role role = Role.from(user.getRole()).orElseThrow(this::unauthorized);
        return authMapper.toUserInfo(user, role);
    }

    @Override
    public void logout(Long userId) {
        // Stateless JWT: không có phiên phía server để hủy, chỉ ghi log phục vụ audit.
        log.info("User id={} logged out", userId);
    }

    private BusinessException invalidCredentials() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS,
                INVALID_CREDENTIALS_MESSAGE);
    }

    private BusinessException unauthorized() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                "Authentication required");
    }
}
