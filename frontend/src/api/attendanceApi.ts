import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type {
  CreateDailyLogPayload,
  DailyLogDetailResponse,
  DailyLogListResponse,
  DailyLogSaveResponse,
  EmployeeAttendanceQuery,
  MasterTaskListResponse,
  ProjectListResponse,
  UpdateDailyLogPayload,
} from '@/types/attendance';

export const attendanceApi = {
  async getMonthlyDailyLogs(query: EmployeeAttendanceQuery): Promise<DailyLogListResponse> {
    const { data } = await axiosClient.get<ApiResponse<DailyLogListResponse>>('/daily-logs', {
      params: query,
    });
    return data.data;
  },

  async getDailyLogByWorkDate(
    workDate: string,
    userId?: number,
  ): Promise<DailyLogDetailResponse> {
    const { data } = await axiosClient.get<ApiResponse<DailyLogDetailResponse>>(
      `/daily-logs/${workDate}`,
      { params: userId ? { userId } : undefined },
    );
    return data.data;
  },

  async getDailyLogDetail(
    workDate: string,
    userId?: number,
  ): Promise<DailyLogDetailResponse> {
    return this.getDailyLogByWorkDate(workDate, userId);
  },

  async createDailyLog(payload: CreateDailyLogPayload): Promise<DailyLogSaveResponse> {
    const { data } = await axiosClient.post<ApiResponse<DailyLogSaveResponse>>(
      '/daily-logs',
      payload,
    );
    return data.data;
  },

  async updateDailyLog(
    dailyId: number,
    payload: UpdateDailyLogPayload,
  ): Promise<DailyLogSaveResponse> {
    const { data } = await axiosClient.put<ApiResponse<DailyLogSaveResponse>>(
      `/daily-logs/${dailyId}`,
      payload,
    );
    return data.data;
  },

  async getMasterTasks(departmentId?: number): Promise<MasterTaskListResponse> {
    const { data } = await axiosClient.get<ApiResponse<MasterTaskListResponse>>('/master/tasks', {
      params: departmentId ? { departmentId } : undefined,
    });
    return data.data;
  },

  async getActiveProjects(size = 100): Promise<ProjectListResponse> {
    const { data } = await axiosClient.get<ApiResponse<ProjectListResponse>>('/projects', {
      params: { memberOnly: true, isActive: true, page: 1, size },
    });
    return data.data;
  },
};
