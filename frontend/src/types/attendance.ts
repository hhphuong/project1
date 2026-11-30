import type { PaginationMeta } from '@/types/api';

export type UserRole = 'MANAGER' | 'STAFF';
export type DayType = 'WORKDAY' | 'WEEKEND' | 'HOLIDAY';
export type DayOfWeekCode = 'MON' | 'TUE' | 'WED' | 'THU' | 'FRI' | 'SAT' | 'SUN';

export interface CurrentUserInfo {
  userId: number;
  userName: string;
  fullname: string;
  role: UserRole;
  departmentId: number;
}

export interface DepartmentOption {
  departmentId: number;
  departmentCode: string;
  departmentName: string;
}

export interface EmployeeOption {
  userId: number;
  userName: string;
  fullname: string;
  departmentId: number;
}

export interface ReportFilterResponse {
  departments: DepartmentOption[];
  users: EmployeeOption[];
  selectedDepartmentId: number | null;
}

export interface EmployeeAttendanceQuery {
  month?: string;
  userId?: number;
  recordedOnly?: boolean;
  page?: number;
  size?: number;
}

export interface DailyLogSummary {
  workingDays: number;
  totalRegularMinutes: number;
  totalOvertimeMinutes: number;
  totalActualMinutes: number;
}

export interface DailyLogItem {
  workDate: string;
  dayOfWeek: DayOfWeekCode;
  dayType: DayType;
  holidayName: string | null;
  dailyId: number | null;
  checkInTime: string | null;
  checkOutTime: string | null;
  breakMinutes: number | null;
  regularMinutes: number | null;
  overtimeMinutes: number | null;
  actualMinutes: number | null;
  canEdit: boolean;
}

export interface DailyLogListResponse {
  yearMonth: string;
  isLocked: boolean;
  lockDeadline: string;
  summary: DailyLogSummary;
  days: DailyLogItem[];
  pagination: PaginationMeta;
}

export interface DailyLogDetailItem {
  logDetailId: number;
  projectId: number;
  projectCode: string;
  projectName: string;
  taskId: number;
  taskCode: string;
  taskName: string;
  effortMinutes: number;
}

export interface DailyLogDetailResponse {
  userId: number;
  userName: string;
  fullname: string;
  workDate: string;
  dayOfWeek: DayOfWeekCode;
  isLocked: boolean;
  exists: boolean;
  dailyId: number | null;
  checkInTime: string | null;
  checkOutTime: string | null;
  breakMinutes: number | null;
  regularMinutes: number | null;
  overtimeMinutes: number | null;
  actualMinutes: number | null;
  details: DailyLogDetailItem[];
}
