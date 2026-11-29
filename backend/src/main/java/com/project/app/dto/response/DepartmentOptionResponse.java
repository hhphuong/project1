package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentOptionResponse {

    private Integer departmentId;
    private String departmentCode;
    private String departmentName;
}
