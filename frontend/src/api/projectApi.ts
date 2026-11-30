import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type { ProjectDetailResponse } from '@/types/project';

export const projectApi = {
  /** API-13: chi tiết dự án & danh sách thành viên (POP-02). */
  async getProjectDetail(projectId: number): Promise<ProjectDetailResponse> {
    const { data } = await axiosClient.get<ApiResponse<ProjectDetailResponse>>(
      `/projects/${encodeURIComponent(String(projectId))}`,
    );
    return data.data;
  },
};
