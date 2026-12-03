import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type { DailyLogListResponse, EmployeeAttendanceQuery } from '@/types/attendance';

export const attendanceApi = {
  async getMonthlyDailyLogs(query: EmployeeAttendanceQuery): Promise<DailyLogListResponse> {
    const { data } = await axiosClient.get<ApiResponse<DailyLogListResponse>>('/daily-logs', {
      params: query,
    });
    return data.data;
  },
};
