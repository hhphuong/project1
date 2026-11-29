interface ApiErrorOptions {
  status?: number;
  errorCode?: string;
  data?: unknown;
}

/**
 * Lỗi chuẩn hóa từ axiosClient. Vẫn kế thừa Error (message giữ như cũ) để code hiện có không bị ảnh hưởng,
 * đồng thời mang theo HTTP status, errorCode và data (map lỗi theo field) để form hiển thị đúng chỗ.
 */
export class ApiError extends Error {
  readonly status?: number;
  readonly errorCode?: string;
  readonly data?: unknown;

  constructor(message: string, options: ApiErrorOptions = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = options.status;
    this.errorCode = options.errorCode;
    this.data = options.data;
  }

  /** Map lỗi theo field nếu BE gửi `data` dạng `{ field: message }` (VD: VALIDATION_ERROR). */
  get fieldErrors(): Record<string, string> {
    if (!this.data || typeof this.data !== 'object' || Array.isArray(this.data)) {
      return {};
    }
    const result: Record<string, string> = {};
    for (const [key, value] of Object.entries(this.data as Record<string, unknown>)) {
      if (typeof value === 'string') {
        result[key] = value;
      }
    }
    return result;
  }
}
