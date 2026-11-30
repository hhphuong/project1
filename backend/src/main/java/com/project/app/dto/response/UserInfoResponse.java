package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thông tin user trả về ở API-01 / API-03. Tuyệt đối không chứa password.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoResponse {

    private Long userId;
    private String userName;
    private String fullname;
    private String role;
    private Integer departmentId;
    private String departmentName;
}
