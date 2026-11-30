import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { ApiClientError, type ApiResponse } from '@/types/api';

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

/** Lấy các cặp field -> message (chỉ giá trị string) từ `data` của response lỗi. */
function extractFieldErrors(data: unknown): Record<string, string> | undefined {
  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    return undefined;
  }
  const result: Record<string, string> = {};
  for (const [key, value] of Object.entries(data as Record<string, unknown>)) {
    if (typeof value === 'string') {
      result[key] = value;
    }
  }
  return Object.keys(result).length > 0 ? result : undefined;
}

axiosClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status;
    const errorCode = error.response?.data?.errorCode;

    if (status === 401) {
      const requestUrl = error.config?.url ?? '';
      if (!requestUrl.includes('/auth/login')) {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
        if (window.location.pathname !== '/login') {
          window.location.href = '/login';
        }
      }
    }

    const serverMessage = error.response?.data?.message;
    const fieldErrors = extractFieldErrors(error.response?.data?.data);

    if (fieldErrors) {
      const details = Object.values(fieldErrors).join('; ');
      return Promise.reject(
        new ApiClientError(
          details || serverMessage || 'Validation failed',
          status,
          errorCode,
          fieldErrors,
        ),
      );
    }

    const message = serverMessage || error.message || 'An unexpected error occurred';
    return Promise.reject(new ApiClientError(message, status, errorCode));
  },
);

export default axiosClient;
