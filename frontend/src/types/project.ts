import type { PaginationMeta } from '@/types/api';

/** API-12: thành viên rút gọn để hiển thị avatar trên card (tối đa 3). */
export interface MemberPreview {
  userId: number;
  fullname: string;
}

/** API-12: một dự án trong danh sách (card SCR-04). */
export interface ProjectSummary {
  projectId: number;
  projectCode: string;
  projectName: string;
  isActive: boolean;
  /** currentUser là quản lý (is_manager) trong dự án này. */
  isManager: boolean;
  memberCount: number;
  memberPreviews: MemberPreview[];
}

/** API-12: GET /projects (SCR-04). */
export interface ProjectListResponse {
  /** true khi currentUser là MANAGER -> hiện nút `+ 新規プロジェクト`. */
  canCreateProject: boolean;
  projects: ProjectSummary[];
  pagination: PaginationMeta;
}

/** Query params của API-12. Bỏ trống isActive = lấy cả dự án đang hoạt động và đã kết thúc. */
export interface ProjectListParams {
  keyword?: string;
  isActive?: boolean;
  /** true = chỉ dự án currentUser đang tham gia, kể cả MANAGER (dropdown chấm công, BR-16). */
  memberOnly?: boolean;
  page: number;
  size: number;
}

/** API-14: POST /projects (POP-04). Độ dài tối đa khớp DB: name <= 75, code <= 20. */
export interface CreateProjectRequest {
  projectName: string;
  projectCode: string;
  /** Tùy chọn theo contract; POP-04 không gửi (người tạo tự động là manager). */
  memberIds?: number[];
}

/** API-14: kết quả tạo dự án. */
export interface CreateProjectResponse {
  projectId: number;
  projectCode: string;
  projectName: string;
  isActive: boolean;
}

/** Thành viên dự án trả về từ API-13. */
export interface ProjectMember {
  userId: number;
  userName: string;
  fullname: string;
  departmentName: string | null;
  isManager: boolean;
}

/** API-13: GET /projects/{projectId} (POP-02). */
export interface ProjectDetailResponse {
  projectId: number;
  projectCode: string;
  projectName: string;
  isActive: boolean;
  /** true khi currentUser là MANAGER -> hiện nút `+ メンバー追加`. */
  canAddMember: boolean;
  members: ProjectMember[];
}

/** API-15: nhân viên có thể chọn để thêm vào dự án (POP-03). */
export interface SelectableUser {
  userId: number;
  userName: string;
  fullname: string;
  departmentName: string | null;
}

/** API-15: GET /users/selectable. */
export interface SelectableUserListResponse {
  users: SelectableUser[];
}

/** API-16: một thành viên cần thêm. POP-03 luôn gửi isManager = false. */
export interface AddProjectMemberItem {
  userId: number;
  isManager: boolean;
}

/** API-16: POST /projects/{projectId}/members. */
export interface AddProjectMembersRequest {
  members: AddProjectMemberItem[];
}

/** API-16: kết quả thêm thành viên. */
export interface AddProjectMembersResponse {
  projectId: number;
  addedCount: number;
}

/** API-17: kết quả gỡ thành viên khỏi dự án. */
export interface RemoveProjectMemberResponse {
  projectId: number;
  userId: number;
}
