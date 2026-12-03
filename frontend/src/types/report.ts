import type { PaginationMeta } from '@/types/api';

export type ManHoursMode = 'PROJECT_TASK' | 'DEPARTMENT_TASK' | 'DEPARTMENT_PROJECT';

export interface ManHoursItem {
  primaryCode: string;
  primaryName: string;
  secondaryCode: string;
  secondaryName: string;
  totalMinutes: number;
  totalFormatted: string;
}

export interface ManHoursSummaryResponse {
  yearMonth: string;
  mode: ManHoursMode;
  totalMinutes: number;
  totalFormatted: string;
  items: ManHoursItem[];
  pagination: PaginationMeta;
}

export interface ManHoursQuery {
  month?: string;
  departmentId?: number | null;
  userId?: number | null;
  mode?: ManHoursMode;
  page?: number;
  size?: number;
}

