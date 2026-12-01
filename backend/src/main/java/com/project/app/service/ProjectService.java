package com.project.app.service;

import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;

public interface ProjectService {

    /**
     * API-12: danh sách dự án có phân trang & tìm theo tên (SCR-04).
     * STAFF chỉ thấy dự án mình tham gia; MANAGER thấy toàn bộ dự án chưa xóa mềm.
     *
     * @param keyword  tùy chọn, tìm theo projectName (trim, <= 100 ký tự)
     * @param isActive tùy chọn, null = cả dự án đang hoạt động và đã kết thúc
     */
    ProjectListResponse getProjects(String keyword, Boolean isActive, Integer page, Integer size);

    /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
    ProjectDetailResponse getProjectDetail(Long projectId);
}
