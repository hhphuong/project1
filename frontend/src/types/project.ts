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
