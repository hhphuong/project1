<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { reportApi } from '@/api/reportApi';
import MonthPickerPopover from '@/components/attendance/MonthPickerPopover.vue';
import BasePagination from '@/components/common/BasePagination.vue';
import CsvExportConfirmModal from '@/components/report/CsvExportConfirmModal.vue';
import ReportFilterSelect, {
  type SelectOptionItem,
} from '@/components/report/ReportFilterSelect.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { DepartmentOption, EmployeeOption } from '@/types/attendance';
import type { ManHoursItem, ManHoursMode } from '@/types/report';

const { notifyError } = useNotification();

const PAGE_SIZE = 20;

interface TabDefinition {
  mode: ManHoursMode;
  label: string;
  col1: string;
  col2: string;
  col3: string;
  col4: string;
}

const TABS: TabDefinition[] = [
  {
    mode: 'PROJECT_TASK',
    label: 'プロジェクト・作業',
    col1: 'プロジェクトコード',
    col2: 'プロジェクト名',
    col3: '作業コード',
    col4: '作業名',
  },
  {
    mode: 'DEPARTMENT_TASK',
    label: '部門・作業',
    col1: '部門コード',
    col2: '部門名',
    col3: '作業コード',
    col4: '作業名',
  },
  {
    mode: 'DEPARTMENT_PROJECT',
    label: '部門・プロジェクト',
    col1: '部門コード',
    col2: '部門名',
    col3: 'プロジェクトコード',
    col4: 'プロジェクト名',
  },
];

function getCurrentYearMonth(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

function getMinYearMonth(baseCurrentMonth: string): string {
  const [yearStr, monthStr] = baseCurrentMonth.split('-');
  return `${Number(yearStr) - 5}-${monthStr}`;
}

const maxMonth = getCurrentYearMonth();
const minMonth = getMinYearMonth(maxMonth);

const selectedMonth = ref<string>(maxMonth);
const selectedDepartmentId = ref<number | null>(null);
const selectedUserId = ref<number | null>(null);
const activeMode = ref<ManHoursMode>('PROJECT_TASK');

const departments = ref<DepartmentOption[]>([]);
const allUsers = ref<EmployeeOption[]>([]);

const items = ref<ManHoursItem[]>([]);
const grandTotalFormatted = ref<string>('00:00');
const page = ref<number>(1);
const totalElements = ref<number>(0);
const totalPages = ref<number>(0);

const loadingFilters = ref<boolean>(false);
const loadingTable = ref<boolean>(false);
const errorMessage = ref<string>('');
const showExportModal = ref<boolean>(false);

const currentTab = computed<TabDefinition>(
  () => TABS.find((t) => t.mode === activeMode.value) ?? TABS[0],
);

const departmentOptions = computed<SelectOptionItem[]>(() => [
  { value: null, label: '全社' },
  ...departments.value.map((d) => ({
    value: d.departmentId,
    label: d.departmentName,
  })),
]);

const visibleUsers = computed<EmployeeOption[]>(() => {
  if (selectedDepartmentId.value == null) {
    return allUsers.value;
  }
  return allUsers.value.filter((u) => u.departmentId === selectedDepartmentId.value);
});

const accountOptions = computed<SelectOptionItem[]>(() => [
  { value: null, label: 'すべて' },
  ...visibleUsers.value.map((u) => ({
    value: u.userId,
    label: u.userName,
    subLabel: u.fullname,
  })),
]);

async function loadFilters() {
  loadingFilters.value = true;
  try {
    const res = await reportApi.getReportFilters();
    departments.value = res.departments;
    allUsers.value = res.users;
  } catch (err) {
    if (err instanceof ApiClientError && err.errorCode === 'FORBIDDEN_ACCESS') {
      notifyError('この画面にアクセスする権限がありません。');
    } else {
      notifyError('フィルター情報の取得に失敗しました。');
    }
  } finally {
    loadingFilters.value = false;
  }
}

async function fetchManHours() {
  loadingTable.value = true;
  errorMessage.value = '';
  try {
    const res = await reportApi.getManHours({
      month: selectedMonth.value,
      departmentId: selectedDepartmentId.value,
      userId: selectedUserId.value,
      mode: activeMode.value,
      page: page.value,
      size: PAGE_SIZE,
    });
    items.value = res.items;
    grandTotalFormatted.value = res.totalFormatted;
    totalElements.value = res.pagination.totalElements;
    totalPages.value = res.pagination.totalPages;
  } catch (err) {
    if (err instanceof ApiClientError) {
      switch (err.errorCode) {
        case 'FORBIDDEN_ACCESS':
          errorMessage.value = 'この画面にアクセスする権限がありません。';
          break;
        case 'VALIDATION_ERROR':
          errorMessage.value = '検索条件が正しくありません。条件を確認してください。';
          break;
        case 'UNAUTHORIZED':
          errorMessage.value = 'ログインの有効期限が切れました。再度ログインしてください。';
          break;
        default:
          errorMessage.value = '工数集計データの取得に失敗しました。時間をおいて再度お試しください。';
      }
    } else {
      errorMessage.value = '工数集計データの取得に失敗しました。時間をおいて再度お試しください。';
    }
  } finally {
    loadingTable.value = false;
  }
}

function handleMonthChange(nextMonth: string) {
  selectedMonth.value = nextMonth;
  page.value = 1;
  fetchManHours();
}

/**
 * 11.3: Khi người dùng chủ động đổi 部署:
 * - Lọc lại danh sách アカウント theo phòng ban mới
 * - Reset アカウント về すべて (null)
 * - Reset page = 1 và tự động fetch lại bảng
 */
function handleDepartmentChange(nextDeptId: number | null) {
  selectedDepartmentId.value = nextDeptId;
  selectedUserId.value = null;
  page.value = 1;
  fetchManHours();
}

/**
 * 11.3: Khi người dùng chủ động đổi アカウント:
 * - Nếu chọn user cụ thể: tự động đồng bộ 部署 theo user.departmentId (không reset アカウント)
 * - Nếu chọn すべて (null): giữ nguyên 部署 hiện tại
 * - Reset page = 1 và tự động fetch lại bảng
 */
function handleUserChange(nextUserId: number | null) {
  selectedUserId.value = nextUserId;
  if (nextUserId != null) {
    const found = allUsers.value.find((u) => u.userId === nextUserId);
    if (found) {
      selectedDepartmentId.value = found.departmentId;
    }
  }
  page.value = 1;
  fetchManHours();
}

function handleTabChange(mode: ManHoursMode) {
  if (activeMode.value === mode) return;
  activeMode.value = mode;
  page.value = 1;
  fetchManHours();
}

function handlePageChange(nextPage: number) {
  page.value = nextPage;
  fetchManHours();
}

function handleExportCsv() {
  showExportModal.value = true;
}

onMounted(async () => {
  await loadFilters();
  await fetchManHours();
});
</script>

<template>
  <section class="scr06-page">
    <div class="card report-card">
      <!-- Filter Bar (11.1, 11.2, 11.3, 11.4 - Auto-refresh, no 表示 button) -->
      <div class="filter-bar">
        <div class="filter-item">
          <span class="filter-label">対象年月：</span>
          <MonthPickerPopover
            :model-value="selectedMonth"
            :min-month="minMonth"
            :max-month="maxMonth"
            :disabled="loadingTable"
            @update:model-value="handleMonthChange"
          />
        </div>

        <div class="filter-item">
          <span class="filter-label">部署：</span>
          <ReportFilterSelect
            :model-value="selectedDepartmentId"
            :options="departmentOptions"
            width="160px"
            :disabled="loadingFilters"
            @update:model-value="handleDepartmentChange"
          />
        </div>

        <div class="filter-item">
          <span class="filter-label">アカウント：</span>
          <ReportFilterSelect
            :model-value="selectedUserId"
            :options="accountOptions"
            :searchable="true"
            search-placeholder="アカウント・氏名で検索"
            width="210px"
            :disabled="loadingFilters"
            @update:model-value="handleUserChange"
          />
        </div>
      </div>

      <!-- Mode Tabs + CSV Export Button (11.5 - 11.8, 11.10) -->
      <div class="toolbar-row">
        <div class="mode-tabs" role="tablist" aria-label="集計モード">
          <button
            v-for="tab in TABS"
            :key="tab.mode"
            type="button"
            role="tab"
            :aria-selected="activeMode === tab.mode"
            class="mode-tab-btn"
            :class="{ 'is-active': activeMode === tab.mode }"
            @click="handleTabChange(tab.mode)"
          >
            {{ tab.label }}
          </button>
        </div>

        <div class="toolbar-right">
          <div class="summary-total-pill" aria-label="合計時間">
            <span class="summary-total-pill__label">合計時間</span>
            <strong class="summary-total-pill__value">{{ grandTotalFormatted }}</strong>
          </div>

          <button type="button" class="csv-export-btn" @click="handleExportCsv">
            <svg
              class="csv-icon"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
            >
              <path d="M12 3v12m0 0l-4-4m4 4l4-4" stroke-linecap="round" stroke-linejoin="round" />
              <path d="M4 17v2a2 2 0 002 2h12a2 2 0 002-2v-2" stroke-linecap="round" />
            </svg>
            <span>CSV出力</span>
          </button>
        </div>
      </div>

      <div v-if="errorMessage" class="alert-error">{{ errorMessage }}</div>

      <!-- Aggregation Table -->
      <div class="table-container">
        <table class="report-table">
          <thead>
            <tr class="column-header-row">
              <th class="col-code">{{ currentTab.col1 }}</th>
              <th class="col-name">{{ currentTab.col2 }}</th>
              <th class="col-code">{{ currentTab.col3 }}</th>
              <th class="col-name">{{ currentTab.col4 }}</th>
              <th class="col-hours">合計時間</th>
            </tr>
          </thead>

          <tbody>
            <tr v-if="loadingTable">
              <td colspan="5" class="state-cell">読み込み中...</td>
            </tr>
            <tr v-else-if="items.length === 0">
              <td colspan="5" class="state-cell">データがありません</td>
            </tr>
            <template v-else>
              <tr v-for="(item, idx) in items" :key="`${item.primaryCode}-${item.secondaryCode}-${idx}`">
                <td class="cell-code">{{ item.primaryCode }}</td>
                <td class="cell-name">{{ item.primaryName }}</td>
                <td class="cell-code">{{ item.secondaryCode }}</td>
                <td class="cell-name">{{ item.secondaryName }}</td>
                <td class="cell-hours">{{ item.totalFormatted }}</td>
              </tr>
            </template>
          </tbody>
        </table>
      </div>

      <!-- Pagination (11.9: 20 records/page, hidden when empty) -->
      <div v-if="totalElements > 0 && totalPages > 0" class="pagination-wrap">
        <BasePagination
          :page="page"
          :total-pages="totalPages"
          :disabled="loadingTable"
          @update:page="handlePageChange"
        />
      </div>
    </div>

    <CsvExportConfirmModal
      v-if="showExportModal"
      :month="selectedMonth"
      :department-id="selectedDepartmentId"
      :user-id="selectedUserId"
      :mode="activeMode"
      :tab-label="currentTab.label"
      @close="showExportModal = false"
    />
  </section>
</template>

<style scoped>
.scr06-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.report-card {
  padding: 22px 24px 26px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px 24px;
}

.filter-item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.filter-label {
  font-size: 0.875rem;
  font-weight: 600;
  color: var(--color-deep-ocean);
  white-space: nowrap;
}

.month-select {
  height: 38px;
  padding: 0 12px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 0.875rem;
  font-weight: 500;
  cursor: pointer;
}

.month-select:focus {
  outline: none;
  border-color: var(--color-brand-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.toolbar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.mode-tabs {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.mode-tab-btn {
  padding: 8px 16px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-ams-text);
  font-size: 0.85rem;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}

.mode-tab-btn:hover:not(.is-active) {
  background: #f1f5f9;
}

.mode-tab-btn.is-active {
  background: var(--color-brand-primary);
  border-color: var(--color-brand-primary);
  color: #ffffff;
}

.toolbar-right {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.summary-total-pill {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 7px 14px;
  border-radius: var(--radius-sm);
  background: #eef5fc;
  border: 1px solid #b8d8f2;
  color: var(--color-deep-ocean);
}

.summary-total-pill__label {
  font-size: 0.82rem;
  font-weight: 600;
  color: var(--color-ams-text);
}

.summary-total-pill__value {
  font-size: 1rem;
  font-weight: 800;
  color: var(--color-brand-primary);
  font-variant-numeric: tabular-nums;
}

.csv-export-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-deep-ocean);
  font-size: 0.85rem;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.csv-export-btn:hover {
  background: #f8fafc;
  border-color: var(--color-secondary);
}

.csv-icon {
  width: 16px;
  height: 16px;
}

.alert-error {
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--color-danger-bg);
  color: var(--color-danger);
  font-size: 0.875rem;
  font-weight: 500;
}

.table-container {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  overflow-x: auto;
}

.report-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 640px;
}

.column-header-row th {
  background: var(--color-table-header);
  color: var(--color-text);
  padding: 12px 16px;
  font-size: 0.85rem;
  font-weight: 700;
  text-align: left;
  white-space: nowrap;
  border-bottom: 1px solid var(--color-ams-border);
}

.column-header-row th.col-hours {
  text-align: right;
}

.col-code {
  width: 17%;
}

.col-name {
  width: 26%;
}

.col-hours {
  width: 14%;
}

.report-table tbody td {
  padding: 12px 16px;
  border-bottom: 1px solid #f1f5f9;
  font-size: 0.88rem;
  color: var(--color-ams-text);
}

.report-table tbody tr:last-child td {
  border-bottom: none;
}

.report-table tbody tr:hover td {
  background: #fafcfe;
}

.cell-code {
  font-weight: 600;
  color: var(--color-deep-ocean);
}

.cell-hours {
  text-align: right;
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.state-cell {
  text-align: center;
  padding: 36px 16px !important;
  color: var(--color-text-muted);
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  padding-top: 4px;
}
</style>

