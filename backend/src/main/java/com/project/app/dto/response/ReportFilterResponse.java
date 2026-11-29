package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportFilterResponse {

    private List<DepartmentOptionResponse> departments;
    private List<UserOptionResponse> users;
    private Integer selectedDepartmentId;
}
