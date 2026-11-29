export interface ApiResponse<T> {
  success: boolean;
  /** Mã lỗi chuẩn từ BE (VD: INVALID_CREDENTIALS). Chỉ có khi success = false. */
  errorCode?: string;
  message: string;
  data: T;
  timestamp: string;
}

export interface PaginationMeta {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/**
 * Lỗi chuẩn hóa từ axiosClient: giữ HTTP status, errorCode và details (map lỗi theo field,
 * VD: VALIDATION_ERROR -> { userName: '...' }) để form hiển thị lỗi đúng chỗ.
 */
export class ApiClientError extends Error {
  status?: number;
  errorCode?: string;
  details?: Record<string, string>;

  constructor(
    message: string,
    status?: number,
    errorCode?: string,
    details?: Record<string, string>,
  ) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.errorCode = errorCode;
    this.details = details;
  }
}
