package com.project.app.security;

import com.project.app.common.exception.BusinessException;
import com.project.app.entity.User;
import com.project.app.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
@RequiredArgsConstructor
public class CurrentUserProvider {

    private static final String DEV_USER_HEADER = "X-Dev-User-Id";
    private static final Long DEFAULT_DEV_USER_ID = 1L;

    private final UserRepository userRepository;

    public CurrentUser getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            User user = userRepository.findByUserNameAndDeletedAtIsNull(authentication.getName())
                    .orElseThrow(() -> new BusinessException(
                            HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Invalid user session"));
            return toCurrentUser(user);
        }

        // TODO(SCR-01): Remove dev fallback once JwtAuthenticationFilter is merged and SecurityConfig enforces .authenticated()
        Long devUserId = resolveDevUserId();
        User devUser = userRepository.findByUserIdAndDeletedAtIsNull(devUserId)
                .orElseThrow(() -> new BusinessException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "Dev fallback user not found with userId: " + devUserId));
        return toCurrentUser(devUser);
    }

    private Long resolveDevUserId() {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            String headerValue = request.getHeader(DEV_USER_HEADER);
            if (headerValue != null && !headerValue.isBlank()) {
                try {
                    return Long.parseLong(headerValue.trim());
                } catch (NumberFormatException ex) {
                    throw new BusinessException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_ERROR",
                            "Invalid X-Dev-User-Id header");
                }
            }
        }
        return DEFAULT_DEV_USER_ID;
    }

    private CurrentUser toCurrentUser(User user) {
        return new CurrentUser(
                user.getUserId(),
                user.getUserName(),
                user.getFullname(),
                user.getNormalizedRole(),
                user.getDepartmentId());
    }
}
