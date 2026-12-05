<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { attendanceApi } from '@/api/attendanceApi';
import AttendanceDetailModal from '@/components/attendance/AttendanceDetailModal.vue';
import DailyLogModal from '@/components/attendance/DailyLogModal.vue';
import MonthPickerPopover from '@/components/attendance/MonthPickerPopover.vue';
import BaseButton from '@/components/common/BaseButton.vue';
import BasePagination from '@/components/common/BasePagination.vue';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError, type PaginationMeta } from '@/types/api';
import type { DailyLogItem, DayOfWeekCode } from '@/types/attendance';

const PAGE_SIZE = 10;

const router = useRouter();
const authStore = useAuthStore();
const { notifyError } = useNotification();

function getCurrentYearMonth(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
}

function getMinYearMonth(baseCurrentMonth: string): string {
  const [yearStr, monthStr] = baseCurrentMonth.split('-');
  return `${Number(yearStr) - 5}-${monthStr}`;
}

function shiftYearMonth(yearMonth: string, deltaMonths: number): string {
  const [yearStr, monthStr] = yearMonth.split('-');
  const target = new Date(Number(yearStr), Number(monthStr) - 1 + deltaMonths, 1);
  const year = target.getFullYear();
  const month = String(target.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
}

const maxMonth = getCurrentYearMonth();
const minMonth = getMinYearMonth(maxMonth);

const selectedMonth = ref<string>(maxMonth);
const currentPage = ref<number>(1);
const isLocked = ref<boolean>(false);
const days = ref<DailyLogItem[]>([]);
const pagination = ref<PaginationMeta>({
  page: 1,
  size: PAGE_SIZE,
  totalElements: 0,
  totalPages: 0,
});
const loading = ref<boolean>(false);

// POP-01 modal state
const isCreateModalOpen = ref<boolean>(false);

// POP-08 modal state
const isDetailModalOpen = ref<boolean>(false);
const selectedDetailWorkDate = ref<string | null>(null);

const accountName = computed<string>(() => authStore.user?.userName ?? '');
const currentUserFullname = computed<string>(() => authStore.user?.fullname ?? '');
const canShiftPrev = computed<boolean>(() => selectedMonth.value > minMonth);
const canShiftNext = computed<boolean>(() => selectedMonth.value < maxMonth);

const DAY_OF_WEEK_JP: Record<DayOfWeekCode, string> = {
  MON: '月',
  TUE: '火',
  WED: '水',
  THU: '木',
  FRI: '金',
  SAT: '土',
  SUN: '日',
};

function formatMonthDay(workDate: string): string {
  const parts = workDate.split('-');
  if (parts.length !== 3) {
    return workDate;
  }
  return `${Number(parts[1])}/${Number(parts[2])}`;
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

async function fetchMonthlyLogs(pageToLoad = currentPage.value): Promise<void> {
  loading.value = true;
  try {
    const response = await attendanceApi.getMonthlyDailyLogs({
      month: selectedMonth.value,
      recordedOnly: true,
      page: pageToLoad,
      size: PAGE_SIZE,
    });
    isLocked.value = response.isLocked;
    days.value = response.days;
    pagination.value = response.pagination;
    currentPage.value = response.pagination.page;
  } catch (err) {
    if (err instanceof ApiClientError) {
      if (err.status === 401) {
        return;
      }
      if (err.errorCode === 'MONTH_LOCKED') {
        notifyError('対象月は締め切られているため操作できません。');
        await reloadSilently();
        return;
      }
      notifyError(err.message || '勤怠データの取得に失敗しました。');
      return;
    }
    notifyError(err instanceof Error ? err.message : '勤怠データの取得に失敗しました。');
  } finally {
    loading.value = false;
  }
}

async function reloadSilently(): Promise<void> {
  try {
    const response = await attendanceApi.getMonthlyDailyLogs({
      month: selectedMonth.value,
      recordedOnly: true,
      page: currentPage.value,
      size: PAGE_SIZE,
    });
    isLocked.value = response.isLocked;
    days.value = response.days;
    pagination.value = response.pagination;
  } catch {
    // Keep current screen state if silent reload fails
  }
}

async function handleChangeMonth(nextMonth: string): Promise<void> {
  if (nextMonth < minMonth || nextMonth > maxMonth || nextMonth === selectedMonth.value) {
    return;
  }
  selectedMonth.value = nextMonth;
  currentPage.value = 1;
  await fetchMonthlyLogs(1);
}

async function handleShiftMonth(delta: number): Promise<void> {
  const targetMonth = shiftYearMonth(selectedMonth.value, delta);
  await handleChangeMonth(targetMonth);
}

async function handlePageChange(nextPage: number): Promise<void> {
  if (nextPage === currentPage.value) {
    return;
  }
  currentPage.value = nextPage;
  await fetchMonthlyLogs(nextPage);
}

function handleOpenCreateModal(): void {
  if (isLocked.value) {
    return;
  }
  isCreateModalOpen.value = true;
}

async function handleLogSaved(savedWorkDate: string): Promise<void> {
  isCreateModalOpen.value = false;
  const savedMonth = savedWorkDate.slice(0, 7);
  if (savedMonth >= minMonth && savedMonth <= maxMonth && savedMonth !== selectedMonth.value) {
    selectedMonth.value = savedMonth;
    currentPage.value = 1;
    await fetchMonthlyLogs(1);
    return;
  }
  await fetchMonthlyLogs(currentPage.value);
}

function handleEditRow(item: DailyLogItem): void {
  if (item.dailyId === null || !item.canEdit) {
    return;
  }
  router.push({
    name: 'daily-log-edit',
    params: { workDate: item.workDate },
  });
}

function handleOpenDetailModal(item: DailyLogItem): void {
  if (item.dailyId === null) {
    return;
  }
  selectedDetailWorkDate.value = item.workDate;
  isDetailModalOpen.value = true;
}

function handleCloseDetailModal(): void {
  isDetailModalOpen.value = false;
  selectedDetailWorkDate.value = null;
}

async function handleDetailNotFound(): Promise<void> {
  await fetchMonthlyLogs(currentPage.value);
}

onMounted(() => {
  void fetchMonthlyLogs(1);
});
</script>

<template>
  <section class="attendance-list-page">
    <!-- Filter Card -->
    <div class="filter-card">
      <div class="filter-account">
        <span class="filter-label">アカウント：</span>
        <div
          id="scr02-account"
          class="account-readonly-input"
          aria-readonly="true"
        >
          {{ accountName }}
        </div>
      </div>

      <div class="filter-month">
        <button
          type="button"
          class="month-nav-btn"
          :disabled="!canShiftPrev || loading"
          @click="handleShiftMonth(-1)"
        >
          &lt; 前月
        </button>

        <MonthPickerPopover
          :model-value="selectedMonth"
          :min-month="minMonth"
          :max-month="maxMonth"
          :disabled="loading"
          @update:model-value="handleChangeMonth"
        />

        <button
          type="button"
          class="month-nav-btn"
          :disabled="!canShiftNext || loading"
          @click="handleShiftMonth(1)"
        >
          次月 &gt;
        </button>
      </div>
    </div>

    <!-- Action Bar -->
    <div class="action-bar">
      <BaseButton
        variant="primary"
        :disabled="isLocked || loading"
        :title="isLocked ? '締め切り済みの月は作成できません' : '新規勤怠を登録'"
        @click="handleOpenCreateModal"
      >
        + 作成
      </BaseButton>
    </div>

    <!-- Content Area -->
    <div v-if="loading" class="state-card">
      <span class="loading-spinner" aria-hidden="true"></span>
      <span>読み込み中...</span>
    </div>

    <div v-else-if="days.length === 0" class="state-card state-card--empty">
      <p class="empty-message">該当する勤怠データがありません</p>
    </div>

    <div v-else class="table-card">
      <div class="table-scroll">
        <table class="attendance-table">
          <thead>
            <tr>
              <th class="col-date">日付</th>
              <th class="col-dow">曜日</th>
              <th class="col-time">出勤</th>
              <th class="col-time">退勤</th>
              <th class="col-time">休憩</th>
              <th class="col-time">時間内</th>
              <th class="col-time">残業時間</th>
              <th class="col-action">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in days" :key="item.workDate" :class="getRowClass(item)">
              <td class="col-date cell-date">{{ formatMonthDay(item.workDate) }}</td>
              <td
                class="col-dow"
                :class="{ 'cell-dow--red': item.dayOfWeek === 'SUN' || item.dayType === 'HOLIDAY' }"
                :title="item.dayType === 'HOLIDAY' && item.holidayName ? item.holidayName : undefined"
              >
                {{ DAY_OF_WEEK_JP[item.dayOfWeek] ?? item.dayOfWeek }}
              </td>
              <td class="col-time tabular-nums">{{ item.checkInTime ?? '--:--' }}</td>
              <td class="col-time tabular-nums">{{ item.checkOutTime ?? '--:--' }}</td>
              <td class="col-time tabular-nums">{{ formatMinutesToHHmm(item.breakMinutes) }}</td>
              <td class="col-time tabular-nums">{{ formatMinutesToHHmm(item.regularMinutes) }}</td>
              <td
                class="col-time tabular-nums"
                :class="{ 'cell-overtime--active': (item.overtimeMinutes ?? 0) > 0 }"
              >
                {{ formatMinutesToHHmm(item.overtimeMinutes) }}
              </td>
              <td class="col-action">
                <div v-if="item.dailyId !== null" class="action-btn-group">
                  <button
                    type="button"
                    class="detail-btn"
                    @click="handleOpenDetailModal(item)"
                  >
                    詳細
                  </button>
                  <button
                    v-if="item.canEdit"
                    type="button"
                    class="edit-btn"
                    @click="handleEditRow(item)"
                  >
                    修正
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="pagination.totalPages >= 1" class="pagination-wrapper">
        <BasePagination
          :page="pagination.page"
          :total-pages="pagination.totalPages"
          :disabled="loading"
          @update:page="handlePageChange"
        />
      </div>
    </div>

    <!-- POP-01: Create Daily Log Modal -->
    <DailyLogModal
      :open="isCreateModalOpen"
      @close="isCreateModalOpen = false"
      @saved="handleLogSaved"
    />

    <!-- POP-08: Daily Attendance Detail Modal (Read-only) -->
    <AttendanceDetailModal
      :open="isDetailModalOpen"
      :work-date="selectedDetailWorkDate"
      :fullname="currentUserFullname"
      @close="handleCloseDetailModal"
      @not-found="handleDetailNotFound"
    />
  </section>
</template>

<style scoped>
.attendance-list-page {
  display: flex;
  flex-direction: column;
}

.filter-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  padding: 20px;
  background-color: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}

.filter-account {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filter-label {
  font-size: 0.9rem;
  font-weight: 600;
  color: var(--color-text);
  white-space: nowrap;
}

.account-readonly-input {
  display: flex;
  align-items: center;
  min-width: 220px;
  height: 38px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background-color: var(--color-surface-muted, #f4f7fb);
  color: var(--color-text);
  font-size: 0.92rem;
  cursor: default;
  user-select: none;
}

.account-readonly-input:focus {
  outline: none;
}

.filter-month {
  display: flex;
  align-items: center;
  gap: 8px;
}

.month-nav-btn {
  height: 38px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background-color: var(--color-surface);
  color: var(--color-text);
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.month-nav-btn:hover:not(:disabled) {
  background-color: var(--color-surface-hover, #f0f5fa);
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.month-nav-btn:disabled {
  color: var(--color-disabled, #94a3b8);
  cursor: not-allowed;
  opacity: 0.65;
}

.action-bar {
  display: flex;
  justify-content: flex-end;
  margin: 16px 0;
}

.state-card {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 220px;
  padding: 32px;
  background-color: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  color: var(--color-text-muted);
  font-size: 0.95rem;
}

.empty-message {
  margin: 0;
}

.loading-spinner {
  width: 18px;
  height: 18px;
  border: 2px solid var(--color-border);
  border-top-color: var(--color-primary);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.table-card {
  background-color: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.table-scroll {
  overflow-x: auto;
}

.attendance-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.9rem;
}

.attendance-table th,
.attendance-table td {
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border);
  text-align: center;
  white-space: nowrap;
}

.attendance-table thead th {
  background-color: var(--color-table-header, #f4f7fb);
  color: var(--color-text);
  font-weight: 600;
}

.attendance-row {
  transition: background-color 0.12s ease;
}

.attendance-row:hover {
  background-color: rgba(0, 85, 160, 0.03);
}

.attendance-row--weekend {
  background-color: #fffbeb;
}

.attendance-row--holiday {
  background-color: #fef2f2;
}

.cell-date {
  font-weight: 700;
  color: #12284b;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.cell-overtime--active {
  font-weight: 700;
  color: var(--color-text);
}

.cell-dow--red {
  color: #dc2626;
  font-weight: 600;
}

.action-btn-group {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

.detail-btn,
.edit-btn {
  padding: 5px 14px;
  border: 1px solid #b8d4f0;
  border-radius: var(--radius-sm);
  color: #0055a0;
  font-size: 0.85rem;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.detail-btn {
  background-color: #f4f9fe;
}

.edit-btn {
  background-color: transparent;
}

.detail-btn:hover,
.edit-btn:hover {
  background-color: #e6f2fc;
  border-color: #0055a0;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  padding: 16px;
}
</style>
