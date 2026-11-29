import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { ApiClientError, type ApiResponse } from '@/types/api';

const TOKEN_STORAGE_KEY = 'accessToken';
const DEV_USER_ID_STORAGE_KEY = 'devUserId';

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
    } else {
      // TODO(SCR-01): remove devUserId fallback after SCR-01 is merged
      const devUserId = localStorage.getItem(DEV_USER_ID_STORAGE_KEY);
      if (devUserId) {
        config.headers['X-Dev-User-Id'] = devUserId;
      }
    }
    return config;
  },
  (error) => Promise.reject(error),
);

axiosClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiResponse<Record<string, string>>>) => {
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
    const validationErrors = error.response?.data?.data;

    if (validationErrors && typeof validationErrors === 'object') {
      const details = Object.values(validationErrors).join('; ');
      return Promise.reject(
        new ApiClientError(
          details || serverMessage || 'Validation failed',
          status,
          errorCode,
          validationErrors,
        ),
      );
    }

    const message = serverMessage || error.message || 'An unexpected error occurred';
    return Promise.reject(new ApiClientError(message, status, errorCode));
  },
);

export default axiosClient;