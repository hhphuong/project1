package com.project.app.service.impl;

import com.project.app.dto.response.MasterTaskListResponse;
import com.project.app.dto.response.TaskOptionResponse;
import com.project.app.entity.Task;
import com.project.app.repository.TaskRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.MasterTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MasterTaskServiceImpl implements MasterTaskService {

    private final CurrentUserProvider currentUserProvider;
    private final TaskRepository taskRepository;

    @Override
    public MasterTaskListResponse getTasksByDepartment(Integer departmentId) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Integer targetDeptId = (departmentId != null) ? departmentId : currentUser.departmentId();

        List<Task> tasks = taskRepository.findActiveByDepartmentOrCommon(targetDeptId);
        List<TaskOptionResponse> taskOptions = tasks.stream()
                .map(task -> TaskOptionResponse.builder()
                        .taskId(task.getTaskId())
                        .taskCode(task.getTaskCode())
                        .taskName(task.getTaskName())
                        .common(task.getDepartmentId() == null)
                        .build())
                .toList();

        return MasterTaskListResponse.builder()
                .departmentId(targetDeptId)
                .tasks(taskOptions)
                .build();
    }
}
