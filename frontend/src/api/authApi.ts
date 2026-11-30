import axiosClient from '@/api/axiosClient';
import type { ApiResponse } from '@/types/api';
import type { LoginRequest, LoginResponse, UserInfo } from '@/types/auth';

const RESOURCE_PATH = '/auth';

export const authApi = {
  /** API-01: POST /auth/login */
  async login(payload: LoginRequest): Promise<LoginResponse> {
    const { data } = await axiosClient.post<ApiResponse<LoginResponse>>(
      `${RESOURCE_PATH}/login`,
      payload,
    );
    return data.data;
  },

  /** API-03: GET /auth/me */
  async me(): Promise<UserInfo> {
    const { data } = await axiosClient.get<ApiResponse<UserInfo>>(`${RESOURCE_PATH}/me`);
    return data.data;
  },
};
