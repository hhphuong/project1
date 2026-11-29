import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';
import type { ApiResponse } from '@/types/api';
import { ApiError } from '@/api/apiError';

export const TOKEN_STORAGE_KEY = 'accessToken';

const axiosClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
});

axiosClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error),
);

axiosClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status;

    if (status === 401) {
      const requestUrl = error.config?.url ?? '';
      if (!requestUrl.includes('/auth/login')) {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
        if (window.location.pathname !== '/login') {
          window.location.href = '/login';
        }
      }
    }

    const body = error.response?.data;
    const serverMessage = body?.message;
    const responseData = body?.data;
    const options = { status, errorCode: body?.errorCode, data: responseData };

    // Giữ nguyên cách ghép message như trước để code hiện có (đọc err.message) không bị ảnh hưởng.
    if (responseData && typeof responseData === 'object') {
      const details = Object.values(responseData as Record<string, unknown>).join('; ');
      return Promise.reject(new ApiError(details || serverMessage || 'Validation failed', options));
    }

    const message = serverMessage || error.message || 'An unexpected error occurred';
    return Promise.reject(new ApiError(message, options));
  },
);

export default axiosClient;
