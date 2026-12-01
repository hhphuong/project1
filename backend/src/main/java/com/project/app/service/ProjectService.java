package com.project.app.service;

import com.project.app.dto.request.AddProjectMembersRequest;
import com.project.app.dto.request.CreateProjectRequest;
import com.project.app.dto.response.AddProjectMembersResponse;
import com.project.app.dto.response.CreateProjectResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.RemoveProjectMemberResponse;

public interface ProjectService {

    /**
     * API-12: danh sách dự án có phân trang & tìm theo tên (SCR-04).
     * STAFF chỉ thấy dự án mình tham gia; MANAGER thấy toàn bộ dự án chưa xóa mềm.
     *
     * @param keyword  tùy chọn, tìm theo projectName (trim, <= 100 ký tự)
     * @param isActive   tùy chọn, null = cả dự án đang hoạt động và đã kết thúc
     * @param memberOnly tùy chọn, true = chỉ dự án currentUser đang là thành viên active (kể cả MANAGER;
     *                   dùng cho dropdown chấm công BR-16). STAFF luôn bị lọc theo thành viên.
     */
    ProjectListResponse getProjects(
            String keyword, Boolean isActive, Boolean memberOnly, Integer page, Integer size);

    /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
    ProjectDetailResponse getProjectDetail(Long projectId);

    /**
     * API-14: tạo dự án mới (POP-04). Chỉ MANAGER.
     * Trùng projectCode (kể cả dự án đã xóa mềm, do UNIQUE toàn bảng) -> 409 DUPLICATE_PROJECT_CODE.
     * Cùng 1 transaction: lưu projects (is_active = true) + thêm người tạo vào project_members (is_manager = true).
     */
    CreateProjectResponse createProject(CreateProjectRequest request);

    /**
     * API-16: thêm thành viên vào dự án (POP-03). Chỉ MANAGER, dự án phải đang hoạt động.
     * All-or-nothing: chỉ cần 1 người đang là thành viên active -> 409, không thêm ai.
     * Thành viên từng bị xóa mềm -> khôi phục (deleted_at = NULL) thay vì INSERT.
     */
    AddProjectMembersResponse addMembers(Long projectId, AddProjectMembersRequest request);

    /**
     * API-17: gỡ (xóa mềm) thành viên khỏi dự án (POP-02). Chỉ MANAGER.
     * Không được gỡ chính mình và không được gỡ thành viên có is_manager = true.
     */
    RemoveProjectMemberResponse removeMember(Long projectId, Long userId);
}
