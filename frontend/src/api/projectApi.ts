import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type {
  AddProjectMembersRequest,
  AddProjectMembersResponse,
  CreateProjectRequest,
  CreateProjectResponse,
  ProjectDetailResponse,
  ProjectListParams,
  ProjectListResponse,
  RemoveProjectMemberResponse,
  SelectableUser,
  SelectableUserListResponse,
  UpdateProjectRequest,
} from '@/types/project';

export const projectApi = {
  /** API-12: danh sách dự án có phân trang & tìm theo tên (SCR-04). */
  async getProjects(params: ProjectListParams): Promise<ProjectListResponse> {
    const query: Record<string, string | number | boolean> = {
      page: params.page,
      size: params.size,
    };
    if (params.keyword) {
      query.keyword = params.keyword;
    }
    if (params.isActive !== undefined) {
      query.isActive = params.isActive;
    }
    if (params.memberOnly) {
      query.memberOnly = true;
    }
    if (params.managedOnly) {
      query.managedOnly = true;
    }
    if (params.sort) {
      query.sort = params.sort;
    }
    const { data } = await axiosClient.get<ApiResponse<ProjectListResponse>>('/projects', {
      params: query,
    });
    return data.data;
  },

  /** API-14: tạo dự án mới (POP-04). Người tạo tự động là manager của dự án. */
  async createProject(body: CreateProjectRequest): Promise<CreateProjectResponse> {
    const { data } = await axiosClient.post<ApiResponse<CreateProjectResponse>>('/projects', body);
    return data.data;
  },

  /** API-18: sửa dự án (POP-04 chế độ sửa). Chỉ manager của dự án. */
  async updateProject(
    projectId: number,
    body: UpdateProjectRequest,
  ): Promise<CreateProjectResponse> {
    const { data } = await axiosClient.put<ApiResponse<CreateProjectResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}`,
      body,
    );
    return data.data;
  },

  /** API-19: kết thúc (isActive = false) / mở lại (isActive = true) dự án (POP-02). */
  async updateProjectStatus(projectId: number, isActive: boolean): Promise<CreateProjectResponse> {
    const { data } = await axiosClient.patch<ApiResponse<CreateProjectResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}/status`,
      { isActive },
    );
    return data.data;
  },

  /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
  async getProjectDetail(projectId: number): Promise<ProjectDetailResponse> {
    const { data } = await axiosClient.get<ApiResponse<ProjectDetailResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}`,
    );
    return data.data;
  },

  /** API-15: nhân viên có thể thêm vào dự án (loại thành viên đang active của excludeProjectId). */
  async getSelectableUsers(excludeProjectId: number, keyword?: string): Promise<SelectableUser[]> {
    const params: Record<string, string | number> = { excludeProjectId };
    if (keyword) {
      params.keyword = keyword;
    }
    const { data } = await axiosClient.get<ApiResponse<SelectableUserListResponse>>(
      '/users/selectable',
      { params },
    );
    return data.data.users;
  },

  /** API-16: thêm thành viên vào dự án (POP-03). */
  async addMembers(
    projectId: number,
    body: AddProjectMembersRequest,
  ): Promise<AddProjectMembersResponse> {
    const { data } = await axiosClient.post<ApiResponse<AddProjectMembersResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}/members`,
      body,
    );
    return data.data;
  },

  /** API-17: gỡ (xóa mềm) thành viên khỏi dự án (POP-02). */
  async removeMember(projectId: number, userId: number): Promise<RemoveProjectMemberResponse> {
    const { data } = await axiosClient.delete<ApiResponse<RemoveProjectMemberResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}/members/${encodeURIComponent(String(userId))}`,
    );
    return data.data;
  },
};
