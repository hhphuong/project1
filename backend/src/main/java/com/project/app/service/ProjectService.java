package com.project.app.service;

import com.project.app.dto.response.ProjectDetailResponse;

public interface ProjectService {

    /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
    ProjectDetailResponse getProjectDetail(Long projectId);
}
