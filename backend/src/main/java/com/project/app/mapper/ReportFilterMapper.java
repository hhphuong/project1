package com.project.app.mapper;

import com.project.app.dto.response.DepartmentOptionResponse;
import com.project.app.dto.response.UserOptionResponse;
import com.project.app.entity.Department;
import com.project.app.entity.User;
import org.springframework.stereotype.Component;

@Component
public class ReportFilterMapper {

    public DepartmentOptionResponse toDepartmentOption(Department department) {
        return DepartmentOptionResponse.builder()
                .departmentId(department.getDepartmentId())
                .departmentCode(department.getDepartmentCode())
                .departmentName(department.getDepartmentName())
                .build();
    }

    public UserOptionResponse toUserOption(User user) {
        return UserOptionResponse.builder()
                .userId(user.getUserId())
                .userName(user.getUserName())
                .fullname(user.getFullname())
                .departmentId(user.getDepartmentId())
                .build();
    }
}
