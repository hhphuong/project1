package com.project.app.common.exception;

/**
 * Danh mục mã lỗi chuẩn (docs/01-api-contract-and-errors.md §3).
 */
public final class ErrorCode {

    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String EFFORT_MISMATCH = "EFFORT_MISMATCH";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String FORBIDDEN_ACCESS = "FORBIDDEN_ACCESS";
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    public static final String DUPLICATE_WORK_DATE = "DUPLICATE_WORK_DATE";
    public static final String DUPLICATE_PROJECT_CODE = "DUPLICATE_PROJECT_CODE";
    public static final String DUPLICATE_PROJECT_MEMBER = "DUPLICATE_PROJECT_MEMBER";
    public static final String MONTH_LOCKED = "MONTH_LOCKED";
    public static final String FUTURE_DATE_NOT_ALLOWED = "FUTURE_DATE_NOT_ALLOWED";
    public static final String INTERNAL_SERVER_ERROR = "INTERNAL_SERVER_ERROR";

    private ErrorCode() {
    }
}
