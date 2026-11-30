<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { useRouter } from 'vue-router';
import AccountSearchSelect from '@/components/attendance/AccountSearchSelect.vue';
import EmployeeAttendanceDetailModal from '@/components/attendance/EmployeeAttendanceDetailModal.vue';
import BaseButton from '@/components/common/BaseButton.vue';
import BasePagination from '@/components/common/BasePagination.vue';
import { useCurrentUser } from '@/composables/useCurrentUser';
import { useNotification } from '@/composables/useNotification';
import { useManagerAttendanceStore } from '@/stores/managerAttendanceStore';
import { ApiClientError } from '@/types/api';
import type { DailyLogItem, DayOfWeekCode } from '@/types/attendance';

const router = useRouter();
const { currentUser } = useCurrentUser();
const { notifyError } = useNotification();
const store = useManagerAttendanceStore();

const {
  employees,
  selectedUserId,
  selectedMonth,
  days,
  pagination,
  selectedEmployee,
  loadingFilters,
  loadingLogs,
} = storeToRefs(store);

// POP-05 modal state
const isDetailModalOpen = ref<boolean>(false);
const selectedWorkDate = ref<string | null>(null);

const isLoading = computed<boolean>(() => loadingFilters.value || loadingLogs.value);

const DAY_OF_WEEK_JP: Record<DayOfWeekCode, string> = {
  MON: '月',
  TUE: '火',
  WED: '水',
  THU: '木',
  FRI: '金',
  SAT: '土',
  SUN: '日',
};

interface MonthOption {
  value: string;
  label: string;
}

const monthOptions = computed<MonthOption[]>(() => {
  const now = new Date();
  const baseYear = now.getFullYear();
  const baseMonth = now.getMonth();
  const values = new Set<string>();

  for (let offset = -24; offset <= 12; offset += 1) {
    const d = new Date(baseYear, baseMonth + offset, 1);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    values.add(`${y}-${m}`);
  }

  if (selectedMonth.value) {
    values.add(selectedMonth.value);
  }

  return Array.from(values)
    .sort()
    .reverse()
    .map((value) => {
      const [y, m] = value.split('-');
      return {
        value,
        label: `${y}年${m}月`,
      };
    });
});

function formatMonthDay(workDate: string): string {
  const parts = workDate.split('-');
  if (parts.length !== 3) {
    return workDate;
  }
  const month = Number(parts[1]);
  const day = Number(parts[2]);
  return `${month}/${day}`;
}

function formatMinutesToHHmm(minutes: number | null): string {
  if (minutes === null || minutes === undefined) {
    return '--:--';
  }
  const safe = Math.max(0, minutes);
  const hours = Math.floor(safe / 60);
  const mins = safe % 60;
  return `${String(hours).padStart(2, '0')}:${String(mins).padStart(2, '0')}`;
}

function getRowClass(item: DailyLogItem): string[] {
  const classes = ['attendance-row'];
  if (item.dayType === 'WEEKEND') {
    classes.push('attendance-row--weekend');
  } else if (item.dayType === 'HOLIDAY') {
    classes.push('attendance-row--holiday');
  }
  return classes;
}

async function handleApiError(err: unknown): Promise<void> {
  if (err instanceof ApiClientError) {
    if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
      notifyError('アクセス権限がありません。');
      const hasAttendanceRoute = router
        .getRoutes()
        .some((route) => route.path === '/attendance');
      await router.replace(hasAttendanceRoute ? '/attendance' : '/');
      return;
    }

    if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
      notifyError('対象の社員が見つかりませんでした。社員一覧を再読み込みします。');
      try {
        await store.fetchFilters();
      } catch {
        // Keep current screen state if filter reload also fails
      }
      return;
    }
  }

  const message = err instanceof Error ? err.message : '勤怠データの取得に失敗しました。';
  notifyError(message);
}

async function handleSelectUser(userId: number): Promise<void> {
  try {
    await store.selectUser(userId);
  } catch (err) {
    await handleApiError(err);
  }
}

async function handleMonthSelect(event: Event): Promise<void> {
  const target = event.target as HTMLSelectElement;
  try {
    await store.changeMonth(target.value);
  } catch (err) {
    await handleApiError(err);
  }
}

async function handleShiftMonth(delta: number): Promise<void> {
  try {
    await store.shiftMonth(delta);
  } catch (err) {
    await handleApiError(err);
  }
}

async function handlePageChange(newPage: number): Promise<void> {
  try {
    await store.changePage(newPage);
  } catch (err) {
    await handleApiError(err);
  }
}

function openDetailModal(row: DailyLogItem): void {
  selectedWorkDate.value = row.workDate;
  isDetailModalOpen.value = true;
}

function closeDetailModal(): void {
  isDetailModalOpen.value = false;
  selectedWorkDate.value = null;
}

onMounted(async () => {
  try {
    await store.initialize(currentUser.value.userId);
  } catch (err) {
    await handleApiError(err);
  }
});
</script>

<template>
  <section class="manager-attendance">
    <div class="page-header">
      <div class="page-title-group">
        <h1 class="page-title">社員勤怠情報</h1>
        <p v-if="selectedEmployee" class="page-subtitle">
          対象社員：{{ selectedEmployee.userName }} ({{ selectedEmployee.fullname }})
        </p>
      </div>
    </div>

    <div class="card filter-card">
      <div class="filter-left">
        <AccountSearchSelect
          :model-value="selectedUserId"
          :options="employees"
          :loading="loadingFilters"
          :disabled="loadingLogs"
          @update:model-value="handleSelectUser"
        />
      </div>

      <div class="filter-right">
        <BaseButton
          variant="secondary"
          :disabled="isLoading"
          @click="handleShiftMonth(-1)"
        >
          &lt; 前月
        </BaseButton>

        <div class="month-select-wrap">
          <label for="manager-attendance-month" class="sr-only">対象月</label>
          <select
            id="manager-attendance-month"
            class="form-input month-select"
            :value="selectedMonth"
            :disabled="isLoading"
            @change="handleMonthSelect"
          >
            <option v-for="option in monthOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>

        <BaseButton
          variant="secondary"
          :disabled="isLoading"
          @click="handleShiftMonth(1)"
        >
          次月 &gt;
        </BaseButton>
      </div>
    </div>

    <div class="card table-card">
      <div v-if="isLoading" class="state-box" role="status" aria-live="polite">
        <span class="spinner" aria-hidden="true" />
        <span>勤怠データを読み込み中です...</span>
      </div>

      <div v-else-if="days.length === 0" class="state-box state-box--empty">
        該当する勤怠データがありません
      </div>

      <div v-else class="table-wrapper">
        <table class="data-table attendance-table">
          <thead>
            <tr>
              <th>日付</th>
              <th>曜日</th>
              <th>出勤</th>
              <th>退勤</th>
              <th>休憩</th>
              <th>時間内</th>
              <th>残業時間</th>
              <th class="col-actions">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in days"
              :key="row.workDate"
              :class="getRowClass(row)"
              @click="openDetailModal(row)"
            >
              <td class="cell-date">{{ formatMonthDay(row.workDate) }}</td>
              <td :title="row.holidayName ?? undefined">
                {{ DAY_OF_WEEK_JP[row.dayOfWeek] }}
              </td>
              <td class="cell-time">{{ row.checkInTime ?? '--:--' }}</td>
              <td class="cell-time">{{ row.checkOutTime ?? '--:--' }}</td>
              <td class="cell-time">{{ formatMinutesToHHmm(row.breakMinutes) }}</td>
              <td class="cell-time cell-regular">
                {{ formatMinutesToHHmm(row.regularMinutes) }}
              </td>
              <td
                :class="[
                  'cell-time',
                  { 'cell-overtime-active': (row.overtimeMinutes ?? 0) > 0 },
                ]"
              >
                {{ formatMinutesToHHmm(row.overtimeMinutes) }}
              </td>
              <td class="col-actions">
                <button
                  type="button"
                  class="detail-link-btn"
                  @click.stop="openDetailModal(row)"
                >
                  詳細
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <BasePagination
        v-if="!isLoading && pagination.totalPages >= 1"
        :page="pagination.page"
        :total-pages="pagination.totalPages"
        :disabled="isLoading"
        @update:page="handlePageChange"
      />
    </div>

    <EmployeeAttendanceDetailModal
      :open="isDetailModalOpen"
      :work-date="selectedWorkDate"
      :user-id="selectedUserId"
      @close="closeDetailModal"
    />
  </section>
</template>

<style scoped>
.manager-attendance {
  display: flex;
  flex-direction: column;
  gap: 16px;
  color: var(--color-ams-text);
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.page-title-group {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.page-title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.page-subtitle {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-muted);
}

.filter-card {
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-lg);
  padding: 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}

.filter-left {
  display: flex;
  align-items: center;
  flex: 1 1 320px;
}

.filter-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.month-select-wrap {
  min-width: 144px;
}

.month-select {
  border-color: var(--color-ams-border);
  border-radius: 8px;
  color: var(--color-deep-ocean);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  text-align: center;
  cursor: pointer;
}

.table-card {
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-lg);
  padding: 20px;
}

.attendance-table th {
  background-color: var(--color-table-header);
  color: var(--color-deep-ocean);
  font-size: 14px;
  font-weight: 700;
  text-transform: none;
  letter-spacing: 0;
  white-space: nowrap;
}

.attendance-table td {
  font-size: 14px;
  color: var(--color-ams-text);
  border-bottom: 1px solid var(--color-ams-border);
}

.attendance-row {
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.attendance-row--weekend {
  background-color: var(--color-weekend-bg);
}

.attendance-row--holiday {
  background-color: var(--color-holiday-bg);
}

.cell-date {
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.cell-time {
  font-variant-numeric: tabular-nums;
}

.cell-overtime-active {
  color: var(--color-warning);
  font-weight: 700;
}

.col-actions {
  text-align: center;
  width: 96px;
}

.detail-link-btn {
  padding: 5px 14px;
  border: 1px solid var(--color-secondary);
  border-radius: var(--radius-sm);
  background-color: #ffffff;
  color: var(--color-brand-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.detail-link-btn:hover {
  background-color: var(--color-brand-primary);
  border-color: var(--color-brand-primary);
  color: #ffffff;
}

.state-box {
  min-height: 180px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  font-size: 14px;
  color: var(--color-text-muted);
}

.state-box--empty {
  color: var(--color-ams-text);
}

.spinner {
  width: 20px;
  height: 20px;
  border: 2px solid var(--color-ams-border);
  border-top-color: var(--color-brand-primary);
  border-radius: 999px;
  animation: spin 0.75s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
</style>
