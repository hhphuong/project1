import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { attendanceApi } from '@/api/attendanceApi';
import { reportApi } from '@/api/reportApi';
import type {
  DailyLogItem,
  DailyLogListResponse,
  DailyLogSummary,
  DepartmentOption,
  EmployeeOption,
} from '@/types/attendance';
import type { PaginationMeta } from '@/types/api';

function getCurrentYearMonth(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
}

function addMonths(yearMonth: string, delta: number): string {
  const [yearStr, monthStr] = yearMonth.split('-');
  const year = Number(yearStr);
  const monthIndex = Number(monthStr) - 1;
  const target = new Date(year, monthIndex + delta, 1);
  const nextYear = target.getFullYear();
  const nextMonth = String(target.getMonth() + 1).padStart(2, '0');
  return `${nextYear}-${nextMonth}`;
}

export const useManagerAttendanceStore = defineStore('managerAttendance', () => {
  const departments = ref<DepartmentOption[]>([]);
  const employees = ref<EmployeeOption[]>([]);
  const excludedUserId = ref<number | null>(null);
  const selectedUserId = ref<number | null>(null);
  const selectedMonth = ref<string>(getCurrentYearMonth());
  const page = ref<number>(1);
  const size = ref<number>(10);

  const attendanceData = ref<DailyLogListResponse | null>(null);
  const loadingFilters = ref<boolean>(false);
  const loadingLogs = ref<boolean>(false);
  const error = ref<string | null>(null);

  const days = computed<DailyLogItem[]>(() => attendanceData.value?.days ?? []);

  const pagination = computed<PaginationMeta>(
    () =>
      attendanceData.value?.pagination ?? {
        page: page.value,
        size: size.value,
        totalElements: 0,
        totalPages: 0,
      },
  );

  const summary = computed<DailyLogSummary>(
    () =>
      attendanceData.value?.summary ?? {
        workingDays: 0,
        totalRegularMinutes: 0,
        totalOvertimeMinutes: 0,
        totalActualMinutes: 0,
      },
  );

  const selectedEmployee = computed<EmployeeOption | null>(() => {
    if (selectedUserId.value === null) {
      return null;
    }
    return employees.value.find((emp) => emp.userId === selectedUserId.value) ?? null;
  });

  async function fetchFilters(excludeId?: number): Promise<void> {
    if (excludeId !== undefined) {
      excludedUserId.value = excludeId;
    }
    loadingFilters.value = true;
    error.value = null;
    try {
      const result = await reportApi.getReportFilters();
      departments.value = result.departments;
      employees.value =
        excludedUserId.value !== null
          ? result.users.filter((emp) => emp.userId !== excludedUserId.value)
          : result.users;

      if (
        selectedUserId.value !== null &&
        !employees.value.some((emp) => emp.userId === selectedUserId.value)
      ) {
        selectedUserId.value = employees.value[0]?.userId ?? null;
        if (selectedUserId.value === null) {
          attendanceData.value = null;
        }
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : '社員一覧の取得に失敗しました';
      throw err;
    } finally {
      loadingFilters.value = false;
    }
  }

  async function fetchAttendance(): Promise<void> {
    if (selectedUserId.value === null) {
      return;
    }
    loadingLogs.value = true;
    error.value = null;
    try {
      attendanceData.value = await attendanceApi.getMonthlyDailyLogs({
        month: selectedMonth.value,
        userId: selectedUserId.value,
        recordedOnly: true,
        page: page.value,
        size: size.value,
      });
    } catch (err) {
      error.value = err instanceof Error ? err.message : '勤怠データの取得に失敗しました';
      throw err;
    } finally {
      loadingLogs.value = false;
    }
  }

  async function initialize(currentUserId: number): Promise<void> {
    selectedMonth.value = getCurrentYearMonth();
    page.value = 1;
    attendanceData.value = null;
    await fetchFilters(currentUserId);

    if (employees.value.length > 0) {
      selectedUserId.value = employees.value[0].userId;
      await fetchAttendance();
    } else {
      selectedUserId.value = null;
    }
  }

  async function selectUser(userId: number): Promise<void> {
    if (excludedUserId.value !== null && userId === excludedUserId.value) {
      return;
    }
    selectedUserId.value = userId;
    page.value = 1;
    await fetchAttendance();
  }

  async function changeMonth(month: string): Promise<void> {
    selectedMonth.value = month;
    page.value = 1;
    await fetchAttendance();
  }

  async function shiftMonth(delta: number): Promise<void> {
    await changeMonth(addMonths(selectedMonth.value, delta));
  }

  async function changePage(newPage: number): Promise<void> {
    if (newPage < 1 || (pagination.value.totalPages > 0 && newPage > pagination.value.totalPages)) {
      return;
    }
    page.value = newPage;
    await fetchAttendance();
  }

  return {
    departments,
    employees,
    selectedUserId,
    selectedMonth,
    page,
    size,
    attendanceData,
    loadingFilters,
    loadingLogs,
    error,
    days,
    pagination,
    summary,
    selectedEmployee,
    fetchFilters,
    fetchAttendance,
    initialize,
    selectUser,
    changeMonth,
    shiftMonth,
    changePage,
  };
});
