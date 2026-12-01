import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type {
  ProjectDetailResponse,
  ProjectListParams,
  ProjectListResponse,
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
    const { data } = await axiosClient.get<ApiResponse<ProjectListResponse>>('/projects', {
      params: query,
    });
    return data.data;
  },

  /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
  async getProjectDetail(projectId: number): Promise<ProjectDetailResponse> {
    const { data } = await axiosClient.get<ApiResponse<ProjectDetailResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}`,
    );
    return data.data;
  },
};
