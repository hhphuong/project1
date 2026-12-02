import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type {
  DailyLogDetailResponse,
  DailyLogListResponse,
  EmployeeAttendanceQuery,
} from '@/types/attendance';

export const attendanceApi = {
  async getMonthlyDailyLogs(query: EmployeeAttendanceQuery): Promise<DailyLogListResponse> {
    const { data } = await axiosClient.get<ApiResponse<DailyLogListResponse>>('/daily-logs', {
      params: query,
    });
    return data.data;
  },

  async getDailyLogDetail(workDate: string, userId?: number): Promise<DailyLogDetailResponse> {
    const params = userId !== undefined ? { userId } : undefined;
    const { data } = await axiosClient.get<ApiResponse<DailyLogDetailResponse>>(
      `/daily-logs/${encodeURIComponent(workDate)}`,
      { params },
    );
    return data.data;
  },
};
