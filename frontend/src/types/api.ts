export interface ApiResponse<T> {
  success: boolean;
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
