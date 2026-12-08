<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { attendanceApi } from '@/api/attendanceApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type { DailyLogDetailResponse, DayOfWeekCode } from '@/types/attendance';

interface Props {
  open: boolean;
  workDate: string | null;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'not-found'): void;
}>();

const authStore = useAuthStore();
const { notifyError } = useNotification();

const loading = ref<boolean>(false);
const errorMessage = ref<string | null>(null);
const detail = ref<DailyLogDetailResponse | null>(null);
let requestSeq = 0;

const DAY_OF_WEEK_JP: Record<DayOfWeekCode, string> = {
  MON: '月',
  TUE: '火',
  WED: '水',
  THU: '木',
  FRI: '金',
  SAT: '土',
  SUN: '日',
};

function formatDateJapanese(workDate: string | null): string {
  if (!workDate) {
    return '';
  }
  const parts = workDate.split('-');
  if (parts.length !== 3) {
    return workDate;
  }
  return `${parts[0]}年${parts[1]}月${parts[2]}日`;
}

function formatMinutesToHmm(minutes: number | null | undefined): string {
  if (minutes === null || minutes === undefined) {
    return '0:00';
  }
  const safe = Math.max(0, minutes);
  const hours = Math.floor(safe / 60);
  const mins = safe % 60;
  return `${hours}:${String(mins).padStart(2, '0')}`;
}

function splitTimeParts(time: string | null | undefined): { hour: string; minute: string } {
  if (!time || !time.includes(':')) {
    return { hour: '--', minute: '--' };
  }
  const [hour, minute] = time.split(':');
  return {
    hour: hour.padStart(2, '0'),
    minute: minute.padStart(2, '0'),
  };
}

const modalTitle = computed<string>(() => {
  const fallbackUserName =
    authStore.user?.fullname?.trim() || authStore.user?.userName?.trim() || '';

  if (detail.value) {
    const jpDate = formatDateJapanese(detail.value.workDate);
    const jpDay = DAY_OF_WEEK_JP[detail.value.dayOfWeek] ?? '';
    const displayName =
      detail.value.fullname?.trim() || detail.value.userName?.trim() || fallbackUserName;
    return `${jpDate} (${jpDay}) ${displayName}`.trim();
  }

  const fallbackDate = formatDateJapanese(props.workDate);
  return fallbackDate ? `${fallbackDate} ${fallbackUserName}`.trim() : '勤怠詳細';
});

const checkInParts = computed(() => splitTimeParts(detail.value?.checkInTime));
const checkOutParts = computed(() => splitTimeParts(detail.value?.checkOutTime));

const totalEffortMinutes = computed<number>(() => {
  if (!detail.value) {
    return 0;
  }
  return detail.value.details.reduce((sum, item) => sum + (item.effortMinutes ?? 0), 0);
});

async function fetchDetail(): Promise<void> {
  if (!props.open || !props.workDate) {
    return;
  }

  const seq = ++requestSeq;
  loading.value = true;
  errorMessage.value = null;
  detail.value = null;

  try {
    const response = await attendanceApi.getDailyLogDetail(props.workDate);
    if (seq !== requestSeq || !props.open) {
      return;
    }
    detail.value = response;
  } catch (err) {
    if (seq !== requestSeq || !props.open) {
      return;
    }

    if (err instanceof ApiClientError) {
      if (err.status === 401) {
        return;
      }
      if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
        notifyError('アクセス権限がありません。');
        emit('close');
        return;
      }
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        notifyError('対象の勤怠データが見つかりませんでした。');
        emit('not-found');
        emit('close');
        return;
      }
    }

    const message = err instanceof Error ? err.message : '勤怠詳細の取得に失敗しました。';
    errorMessage.value = message;
    notifyError(message);
  } finally {
    if (seq === requestSeq) {
      loading.value = false;
    }
  }
}

watch(
  () => [props.open, props.workDate] as const,
  ([isOpen]) => {
    if (isOpen) {
      void fetchDetail();
    } else {
      requestSeq += 1;
      loading.value = false;
      errorMessage.value = null;
      detail.value = null;
    }
  },
  { immediate: true },
);

function handleClose(): void {
  emit('close');
}

function handleEscapeKey(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.open) {
    handleClose();
  }
}

onMounted(() => {
  document.addEventListener('keydown', handleEscapeKey);
});

onBeforeUnmount(() => {
  document.removeEventListener('keydown', handleEscapeKey);
});
</script>

<template>
  <div
    v-if="open"
    class="modal-overlay"
    role="dialog"
    aria-modal="true"
    aria-labelledby="pop08-modal-title"
    @click.self="handleClose"
  >
    <div class="modal-card">
      <header class="modal-header">
        <div class="modal-title-group">
          <span class="modal-title-icon" aria-hidden="true">
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
              <line x1="16" y1="2" x2="16" y2="6" />
              <line x1="8" y1="2" x2="8" y2="6" />
              <line x1="3" y1="10" x2="21" y2="10" />
            </svg>
          </span>
          <h2 id="pop08-modal-title" class="modal-title">{{ modalTitle }}</h2>
        </div>

        <button
          type="button"
          class="modal-close-btn"
          aria-label="閉じる"
          title="閉じる"
          @click="handleClose"
        >
          <svg
            width="20"
            height="20"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </header>

      <div class="modal-body">
        <div v-if="loading" class="modal-state" role="status" aria-live="polite">
          <span class="spinner" aria-hidden="true" />
          <span>勤怠詳細を読み込み中です...</span>
        </div>

        <div v-else-if="errorMessage" class="modal-state modal-state--error">
          <p class="error-text">{{ errorMessage }}</p>
          <BaseButton variant="secondary" @click="fetchDetail">再読み込み</BaseButton>
        </div>

        <div v-else-if="detail && !detail.exists" class="modal-state">
          <span>該当する勤怠データがありません</span>
        </div>

        <template v-else-if="detail && detail.exists">
          <!-- Card 1: 勤怠情報 -->
          <section class="detail-card" aria-labelledby="pop08-attendance-info-heading">
            <h3 id="pop08-attendance-info-heading" class="detail-card__title">勤怠情報</h3>

            <div class="attendance-inputs-row">
              <div class="time-field">
                <label for="pop08-checkin-hour" class="time-field__label">出勤時間</label>
                <div class="time-field__controls">
                  <input
                    id="pop08-checkin-hour"
                    type="text"
                    class="form-input control-disabled control-time"
                    :value="checkInParts.hour"
                    disabled
                  />
                  <span class="time-separator">:</span>
                  <input
                    type="text"
                    aria-label="出勤時間（分）"
                    class="form-input control-disabled control-time"
                    :value="checkInParts.minute"
                    disabled
                  />
                </div>
              </div>

              <div class="time-field">
                <label for="pop08-checkout-hour" class="time-field__label">退勤時間</label>
                <div class="time-field__controls">
                  <input
                    id="pop08-checkout-hour"
                    type="text"
                    class="form-input control-disabled control-time"
                    :value="checkOutParts.hour"
                    disabled
                  />
                  <span class="time-separator">:</span>
                  <input
                    type="text"
                    aria-label="退勤時間（分）"
                    class="form-input control-disabled control-time"
                    :value="checkOutParts.minute"
                    disabled
                  />
                </div>
              </div>

              <div class="time-field">
                <label for="pop08-break-minutes" class="time-field__label">休憩時間</label>
                <div class="time-field__controls">
                  <input
                    id="pop08-break-minutes"
                    type="text"
                    class="form-input control-disabled control-break"
                    :value="detail.breakMinutes ?? 0"
                    disabled
                  />
                  <span class="unit-label">分</span>
                </div>
              </div>
            </div>

            <hr class="section-divider" />

            <div class="kpi-row">
              <div class="kpi-item">
                <span class="kpi-label">所定内勤務時間</span>
                <span class="kpi-value kpi-value--regular">
                  {{ formatMinutesToHmm(detail.regularMinutes) }}
                </span>
              </div>
              <div class="kpi-item">
                <span class="kpi-label">残業時間</span>
                <span class="kpi-value kpi-value--overtime">
                  {{ formatMinutesToHmm(detail.overtimeMinutes) }}
                </span>
              </div>
            </div>
          </section>

          <!-- Card 2: 作業詳細 -->
          <section class="detail-card" aria-labelledby="pop08-work-details-heading">
            <h3 id="pop08-work-details-heading" class="detail-card__title">作業詳細</h3>

            <div v-if="detail.details.length === 0" class="empty-details">
              作業詳細データがありません
            </div>

            <div v-else class="table-wrapper">
              <table class="data-table detail-table">
                <thead>
                  <tr>
                    <th class="col-project">プロジェクト</th>
                    <th class="col-task">作業</th>
                    <th class="col-hour">時間</th>
                    <th class="col-minute">分</th>
                    <th class="col-total">合計</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="item in detail.details" :key="item.logDetailId">
                    <td>
                      <input
                        type="text"
                        :aria-label="`プロジェクト ${item.projectName}`"
                        class="form-input control-disabled"
                        :value="item.projectName"
                        :title="item.projectName"
                        disabled
                      />
                    </td>
                    <td>
                      <input
                        type="text"
                        :aria-label="`作業 ${item.taskName}`"
                        class="form-input control-disabled"
                        :value="item.taskName"
                        :title="item.taskName"
                        disabled
                      />
                    </td>
                    <td>
                      <input
                        type="text"
                        :aria-label="`時間 ${Math.floor(item.effortMinutes / 60)}`"
                        class="form-input control-disabled control-time"
                        :value="Math.floor(item.effortMinutes / 60)"
                        disabled
                      />
                    </td>
                    <td>
                      <input
                        type="text"
                        :aria-label="`分 ${item.effortMinutes % 60}`"
                        class="form-input control-disabled control-time"
                        :value="item.effortMinutes % 60"
                        disabled
                      />
                    </td>
                    <td class="col-total cell-subtotal">
                      {{ formatMinutesToHmm(item.effortMinutes) }}
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="total-effort-row">
              <span class="total-effort-badge">
                合計時間 {{ formatMinutesToHmm(totalEffortMinutes) }}
              </span>
            </div>
          </section>
        </template>
      </div>

      <footer class="modal-footer">
        <BaseButton variant="secondary" @click="handleClose">キャンセル</BaseButton>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background-color: var(--color-modal-overlay);
}

.modal-card {
  width: 92%;
  max-width: 820px;
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  background-color: var(--color-surface);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  color: var(--color-text);
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 24px;
  border-bottom: 1px solid var(--color-ams-border);
  background-color: #ffffff;
  flex-shrink: 0;
}

.modal-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.modal-title-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--color-brand-primary);
  flex-shrink: 0;
}

.modal-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.modal-close-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-ams-text);
  cursor: pointer;
  flex-shrink: 0;
}

.modal-close-btn:hover {
  background-color: var(--color-ams-surface);
}

.modal-body {
  padding: 20px 24px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.modal-state {
  min-height: 180px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  font-size: 14px;
  color: var(--color-text-muted);
}

.modal-state--error {
  color: var(--color-danger);
}

.error-text {
  margin: 0;
}

.spinner {
  width: 24px;
  height: 24px;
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

.detail-card {
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-lg);
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-card__title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.attendance-inputs-row {
  display: flex;
  align-items: flex-end;
  gap: 24px;
  flex-wrap: wrap;
}

.time-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.time-field__label {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-deep-ocean);
}

.time-field__controls {
  display: flex;
  align-items: center;
  gap: 6px;
}

.time-separator {
  font-weight: 700;
  color: var(--color-ams-text);
}

.unit-label {
  font-size: 14px;
  font-weight: 500;
  color: var(--color-ams-text);
}

.control-disabled {
  background-color: var(--color-ams-surface);
  border-color: var(--color-ams-border);
  border-radius: 8px;
  color: var(--color-ams-text);
  font-variant-numeric: tabular-nums;
  cursor: default;
  caret-color: transparent;
  opacity: 1;
}

.control-time {
  width: 72px;
  text-align: center;
}

.control-break {
  width: 76px;
  text-align: center;
}

.section-divider {
  margin: 0;
  border: none;
  border-top: 1px solid var(--color-divider);
}

.kpi-row {
  display: flex;
  align-items: center;
  gap: 48px;
  flex-wrap: wrap;
}

.kpi-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.kpi-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-muted);
}

.kpi-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.kpi-value--regular {
  color: var(--color-success);
}

.kpi-value--overtime {
  color: var(--color-warning);
}

.empty-details {
  padding: 20px 12px;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-muted);
}

.detail-table th {
  background-color: var(--color-table-header-soft);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-sm);
  font-weight: 700;
  text-transform: none;
  letter-spacing: 0;
  border-bottom: 1px solid var(--color-border);
  white-space: nowrap;
}

.detail-table td {
  padding: 10px 8px;
  border-bottom: 1px solid var(--color-ams-border);
  vertical-align: middle;
}

.detail-table tbody tr:hover {
  background-color: transparent;
}

.col-project {
  min-width: 190px;
}

.col-task {
  min-width: 170px;
}

.col-hour,
.col-minute {
  width: 84px;
}

.col-total {
  width: 84px;
  text-align: right;
  white-space: nowrap;
}

.cell-subtotal {
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.total-effort-row {
  display: flex;
  justify-content: flex-end;
}

.total-effort-badge {
  display: inline-flex;
  align-items: center;
  padding: 6px 14px;
  border-radius: var(--radius-sm);
  background-color: var(--color-primary-soft);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-body);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  padding: 14px var(--space-6);
  border-top: 1px solid var(--color-border);
  background-color: var(--color-bg);
  flex-shrink: 0;
}
</style>
