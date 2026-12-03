package com.project.app.service;

import com.project.app.dto.request.AddProjectMembersRequest;
import com.project.app.dto.request.CreateProjectRequest;
import com.project.app.dto.request.UpdateProjectRequest;
import com.project.app.dto.request.UpdateProjectStatusRequest;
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
     * @param managedOnly tùy chọn, true = chỉ dự án currentUser là manager active (bộ lọc `管理中` trên SCR-04).
     *                    STAFF -> danh sách rỗng.
     * @param sort        tùy chọn, CODE (mặc định, projectCode ASC) | NEWEST (mới thêm trước, SCR-04); khác -> 400.
     */
    ProjectListResponse getProjects(
            String keyword, Boolean isActive, Boolean memberOnly, Boolean managedOnly,
            String sort, Integer page, Integer size);

    /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
    ProjectDetailResponse getProjectDetail(Long projectId);

    /**
     * API-14: tạo dự án mới (POP-04). Chỉ MANAGER.
     * Trùng projectCode (kể cả dự án đã xóa mềm, do UNIQUE toàn bảng) -> 409 DUPLICATE_PROJECT_CODE.
     * Cùng 1 transaction: lưu projects (is_active = true) + thêm người tạo vào project_members (is_manager = true).
     */
    CreateProjectResponse createProject(CreateProjectRequest request);

    /**
     * API-18: sửa dự án (POP-04 chế độ sửa). Chỉ MANAGER đồng thời là manager active của dự án.
     * Dự án đã kết thúc -> 400. projectCode chỉ đổi được khi dự án chưa có giờ công (đã có -> 400);
     * mã mới trùng dự án khác (kể cả đã xóa mềm) -> 409 DUPLICATE_PROJECT_CODE.
     */
    CreateProjectResponse updateProject(Long projectId, UpdateProjectRequest request);

    /**
     * API-19: chuyển trạng thái dự án 2 chiều (POP-02): isActive = false (kết thúc) / true (mở lại).
     * Chỉ MANAGER đồng thời là manager active của dự án. Trạng thái trùng trạng thái hiện tại -> 400.
     */
    CreateProjectResponse updateProjectStatus(Long projectId, UpdateProjectStatusRequest request);

    /**
     * API-16: thêm thành viên vào dự án (POP-03). Chỉ MANAGER đồng thời là manager active của dự án (403),
     * dự án phải đang hoạt động. Chỉ thêm thành viên thường: isManager = true -> 400.
     * All-or-nothing: chỉ cần 1 người đang là thành viên active -> 409, không thêm ai.
     * Thành viên từng bị xóa mềm -> khôi phục (deleted_at = NULL, is_manager = false) thay vì INSERT.
     */
    AddProjectMembersResponse addMembers(Long projectId, AddProjectMembersRequest request);

    /**
     * API-17: gỡ (xóa mềm) thành viên khỏi dự án (POP-02). Chỉ MANAGER đồng thời là manager active của dự án.
     * Không được gỡ chính mình và không được gỡ thành viên có is_manager = true.
     */
    RemoveProjectMemberResponse removeMember(Long projectId, Long userId);
}
