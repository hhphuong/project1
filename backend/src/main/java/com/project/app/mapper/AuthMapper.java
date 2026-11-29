package com.project.app.mapper;

import com.project.app.dto.response.LoginResponse;
import com.project.app.dto.response.UserInfoResponse;
import com.project.app.entity.Department;
import com.project.app.entity.User;
import com.project.app.security.Role;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UserInfoResponse toUserInfo(User user, Role role) {
        Department department = user.getDepartment();
        return UserInfoResponse.builder()
                .userId(user.getUserId())
                .userName(user.getUserName())
                .fullname(user.getFullname())
                .role(role.name())
                .departmentId(department != null ? department.getDepartmentId() : null)
                .departmentName(department != null ? department.getDepartmentName() : null)
                .build();
    }

    public LoginResponse toLoginResponse(String accessToken, UserInfoResponse userInfo) {
        return LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .user(userInfo)
                .build();
    }
}
