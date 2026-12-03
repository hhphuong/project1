import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type { ReportFilterResponse } from '@/types/attendance';

export interface ReportFilterParams {
  departmentId?: number;
  userId?: number;
  keyword?: string;
}

export const reportApi = {
  async getReportFilters(params?: ReportFilterParams): Promise<ReportFilterResponse> {
    const { data } = await axiosClient.get<ApiResponse<ReportFilterResponse>>('/reports/filters', {
      params,
    });
    return data.data;
  },
};
