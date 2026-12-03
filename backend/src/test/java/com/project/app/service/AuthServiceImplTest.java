package com.project.app.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.dto.request.LoginRequest;
import com.project.app.dto.response.LoginResponse;
import com.project.app.dto.response.UserInfoResponse;
import com.project.app.entity.Department;
import com.project.app.entity.User;
import com.project.app.mapper.AuthMapper;
import com.project.app.repository.UserRepository;
import com.project.app.security.JwtTokenProvider;
import com.project.app.security.Role;
import com.project.app.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    /** Hash dùng chung cho toàn bộ user trong Database_SampleTest.sql. */
    private static final String SAMPLE_HASH = "$2a$10$KZXlavGydm.h8xU4E5JYrOthOUY6GUujGH/79vfrZGBYUp3yajipi";
    private static final String SAMPLE_PASSWORD = "Password123!";

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(userRepository, PASSWORD_ENCODER, jwtTokenProvider, new AuthMapper());
    }

    private User sampleUser(String role) {
        Department dev = Department.builder()
                .departmentId(1)
                .departmentName("開発部")
                .departmentCode("DEV")
                .build();
        return User.builder()
                .userId(1L)
                .userName("sato kenji")
                .fullname("佐藤 健司")
                .password(SAMPLE_HASH)
                .role(role)
                .departmentId(1)
                .department(dev)
                .build();
    }

    @Test
    void sampleHash_shouldMatchSamplePassword() {
        assertThat(PASSWORD_ENCODER.matches(SAMPLE_PASSWORD, SAMPLE_HASH)).isTrue();
    }

    @Test
    void login_shouldReturnTokenAndUpperCaseRole_whenCredentialsValid() {
        when(userRepository.findActiveByUserName("sato kenji")).thenReturn(Optional.of(sampleUser("manager")));
        when(jwtTokenProvider.generateToken(1L, "sato kenji", Role.MANAGER)).thenReturn("jwt-token");

        LoginResponse response = authService.login(new LoginRequest("sato kenji", SAMPLE_PASSWORD));

        assertThat(response.getAccessToken()).isEqualTo("jwt-token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        UserInfoResponse user = response.getUser();
        assertThat(user.getUserId()).isEqualTo(1L);
        assertThat(user.getUserName()).isEqualTo("sato kenji");
        assertThat(user.getFullname()).isEqualTo("佐藤 健司");
        assertThat(user.getRole()).isEqualTo("MANAGER");
        assertThat(user.getDepartmentId()).isEqualTo(1);
        assertThat(user.getDepartmentName()).isEqualTo("開発部");
    }

    @Test
    void login_shouldNotExposePassword() throws Exception {
        when(userRepository.findActiveByUserName("sato kenji")).thenReturn(Optional.of(sampleUser("staff")));
        when(jwtTokenProvider.generateToken(any(), any(), any())).thenReturn("jwt-token");

        LoginResponse response = authService.login(new LoginRequest("sato kenji", SAMPLE_PASSWORD));
        String json = new ObjectMapper().writeValueAsString(response);

        assertThat(response.getUser().getRole()).isEqualTo("STAFF");
        assertThat(json).doesNotContain("password").doesNotContain(SAMPLE_HASH);
    }

    @Test
    void login_shouldKeepInnerSpaces_andStripOuterSpaces() {
        when(userRepository.findActiveByUserName("sato kenji")).thenReturn(Optional.of(sampleUser("manager")));
        when(jwtTokenProvider.generateToken(any(), any(), any())).thenReturn("jwt-token");

        authService.login(new LoginRequest("  sato kenji  ", SAMPLE_PASSWORD));

        verify(userRepository).findActiveByUserName("sato kenji");
    }

    @Test
    void login_shouldThrowInvalidCredentials_whenPasswordWrong() {
        when(userRepository.findActiveByUserName("sato kenji")).thenReturn(Optional.of(sampleUser("manager")));

        assertThatThrownBy(() -> authService.login(new LoginRequest("sato kenji", "wrong-password")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertInvalidCredentials((BusinessException) ex));
        verify(jwtTokenProvider, never()).generateToken(any(), any(), any());
    }

    @Test
    void login_shouldThrowInvalidCredentials_whenUserNotFoundOrSoftDeleted() {
        // findActiveByUserName đã lọc deleted_at IS NULL -> user bị soft-delete cũng trả empty
        when(userRepository.findActiveByUserName("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", SAMPLE_PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertInvalidCredentials((BusinessException) ex));
    }

    @Test
    void login_shouldThrowInvalidCredentials_whenRoleUnsupported() {
        when(userRepository.findActiveByUserName("sato kenji")).thenReturn(Optional.of(sampleUser("user")));

        assertThatThrownBy(() -> authService.login(new LoginRequest("sato kenji", SAMPLE_PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertInvalidCredentials((BusinessException) ex));
    }

    @Test
    void getCurrentUser_shouldReturnUserInfo_whenActive() {
        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(sampleUser("staff")));

        UserInfoResponse user = authService.getCurrentUser(1L);

        assertThat(user.getRole()).isEqualTo("STAFF");
        assertThat(user.getDepartmentName()).isEqualTo("開発部");
    }

    @Test
    void getCurrentUser_shouldThrowUnauthorized_whenUserDeleted() {
        when(userRepository.findActiveById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser(99L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
                });
    }

    @Test
    void logout_shouldNotTouchRepositoryOrTokenProvider() {
        authService.logout(1L);

        verifyNoInteractions(userRepository, jwtTokenProvider);
    }

    private void assertInvalidCredentials(BusinessException ex) {
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        assertThat(ex.getMessage()).isEqualTo("アカウントまたはパスワードが正しくありません");
    }
}
