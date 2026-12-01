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
  page: number;
  size: number;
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
