package com.project.app.service;

import com.project.app.dto.response.MasterTaskListResponse;

public interface MasterTaskService {

    MasterTaskListResponse getTasksByDepartment(Integer departmentId);
}
