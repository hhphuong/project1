package com.project.app.service;

import com.project.app.dto.response.ProjectListResponse;

public interface ProjectService {

    ProjectListResponse getMyProjects(Boolean isActive, Integer page, Integer size);
}
