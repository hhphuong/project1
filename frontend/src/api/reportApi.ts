import axios from 'axios';
import axiosClient, { TOKEN_STORAGE_KEY } from '@/api/axiosClient';
import { ApiClientError, type ApiResponse } from '@/types/api';
import type { ReportFilterResponse } from '@/types/attendance';
import type {
  CsvExportDownloadResult,
  ManHoursExportQuery,
  ManHoursQuery,
  ManHoursSummaryResponse,
} from '@/types/report';

export interface ReportFilterParams {
  departmentId?: number;
  userId?: number;
  keyword?: string;
}

function extractFilenameFromHeader(disposition: string | undefined, month: string): string {
  if (disposition) {
    const match = disposition.match(/filename\*?=(?:UTF-8''|")?([^";\r\n]+)"?/i);
    if (match?.[1]) {
      return decodeURIComponent(match[1].trim());
    }
  }
  return `manhours_${month.replace('-', '')}.csv`;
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

  async exportManHoursCsv(query: ManHoursExportQuery): Promise<CsvExportDownloadResult> {
    const params: Record<string, string | number> = {
      type: query.type,
      month: query.month,
    };
    if (query.departmentId != null) params.departmentId = query.departmentId;
    if (query.userId != null) params.userId = query.userId;

    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    try {
      const response = await axios.get<Blob>('/reports/man-hours/export', {
        baseURL: axiosClient.defaults.baseURL,
        timeout: axiosClient.defaults.timeout,
        params,
        responseType: 'blob',
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
      });

      const disposition = response.headers['content-disposition'] as string | undefined;
      const filename = extractFilenameFromHeader(disposition, query.month);
      return { blob: response.data, filename };
    } catch (err) {
      if (axios.isAxiosError(err)) {
        const status = err.response?.status;
        if (status === 401) {
          localStorage.removeItem(TOKEN_STORAGE_KEY);
          if (window.location.pathname !== '/login') {
            window.location.href = '/login';
          }
          throw new ApiClientError('Unauthorized', 401, 'UNAUTHORIZED');
        }

        const rawData = err.response?.data;
        if (rawData instanceof Blob) {
          try {
            const text = await rawData.text();
            const parsed = JSON.parse(text) as ApiResponse<unknown>;
            throw new ApiClientError(
              parsed.message || 'CSV export failed',
              status,
              parsed.errorCode,
            );
          } catch (parseErr) {
            if (parseErr instanceof ApiClientError) throw parseErr;
          }
        }
        throw new ApiClientError(err.message || 'CSV export failed', status);
      }
      throw err;
    }
  },
};
