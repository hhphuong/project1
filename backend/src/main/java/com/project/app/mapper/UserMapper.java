package com.project.app.mapper;

import com.project.app.dto.response.SelectableUserResponse;
import com.project.app.entity.Department;
import com.project.app.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    /** API-15: map User (đã fetch department) -> option chọn nhân viên. Không bao giờ trả password. */
    public SelectableUserResponse toSelectableUser(User user) {
        Department department = user.getDepartment();
        return SelectableUserResponse.builder()
                .userId(user.getUserId())
                .userName(user.getUserName())
                .fullname(user.getFullname())
                .departmentName(department != null ? department.getDepartmentName() : null)
                .build();
    }
}
