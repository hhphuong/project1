package com.project.app.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Người dùng hiện tại lấy từ JWT. Không chứa password.
 */
@Getter
public class UserPrincipal implements UserDetails {

    private final Long userId;
    private final String userName;
    private final Role role;

    public UserPrincipal(Long userId, String userName, Role role) {
        this.userId = userId;
        this.userName = userName;
        this.role = role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return null;
    }

    /** Lombok không sinh getter này vì trùng (không phân biệt hoa thường) với getUsername(). */
    public String getUserName() {
        return userName;
    }

    @Override
    public String getUsername() {
        return userName;
    }
}
