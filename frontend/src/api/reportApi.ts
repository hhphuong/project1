import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type { ReportFilterResponse } from '@/types/attendance';
import type { ManHoursQuery, ManHoursSummaryResponse } from '@/types/report';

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

  async getManHours(query: ManHoursQuery): Promise<ManHoursSummaryResponse> {
    const params: Record<string, string | number> = {};
    if (query.month) params.month = query.month;
    if (query.departmentId != null) params.departmentId = query.departmentId;
    if (query.userId != null) params.userId = query.userId;
    if (query.mode) params.mode = query.mode;
    if (query.page != null) params.page = query.page;
    if (query.size != null) params.size = query.size;

    const { data } = await axiosClient.get<ApiResponse<ManHoursSummaryResponse>>(
      '/reports/man-hours',
      { params },
    );
    return data.data;
  },
};
