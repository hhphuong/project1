package com.project.app.security;

public record CurrentUser(
        Long userId,
        String userName,
        String fullname,
        String role,
        Integer departmentId
) {
    public boolean isManager() {
        return "MANAGER".equalsIgnoreCase(role);
    }
}
