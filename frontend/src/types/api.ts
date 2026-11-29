export interface ApiResponse<T> {
  success: boolean;
  /** Mã lỗi chuẩn từ BE (VD: INVALID_CREDENTIALS). Chỉ có khi success = false. */
  errorCode?: string;
  message: string;
  data: T;
  timestamp: string;
}
