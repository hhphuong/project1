package com.project.app.security;

import java.util.Locale;
import java.util.Optional;

/**
 * Role chuẩn của hệ thống. DB (sample data) lưu chữ thường ('manager'/'staff') nên luôn chuẩn hóa qua {@link #from}.
 */
public enum Role {
    STAFF,
    MANAGER;

    public static Optional<Role> from(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (Role role : values()) {
            if (role.name().equals(normalized)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
