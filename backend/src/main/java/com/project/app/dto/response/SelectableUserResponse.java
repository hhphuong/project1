package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** API-15: một nhân viên có thể chọn để thêm vào dự án (POP-03). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelectableUserResponse {

    private Long userId;
    private String userName;
    private String fullname;
    private String departmentName;
}
