<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { attendanceApi } from '@/api/attendanceApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { DailyLogDetailResponse, DayOfWeekCode } from '@/types/attendance';

interface Props {
  open: boolean;
  workDate: string | null;
  fullname?: string;
}

const props = withDefaults(defineProps<Props>(), {
  fullname: '',
});

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'not-found'): void;
}>();

const { notifyError } = useNotification();

const loading = ref<boolean>(false);
const detail = ref<DailyLogDetailResponse | null>(null);

const DAY_OF_WEEK_JP: Record<DayOfWeekCode, string> = {
  MON: '月',
  TUE: '火',
  WED: '水',
  THU: '木',
  FRI: '金',
  SAT: '土',
  SUN: '日',
};

function formatDateHeader(workDate: string | null, dayOfWeek?: DayOfWeekCode): string {
  if (!workDate) {
    return '';
  }
  const parts = workDate.split('-');
  if (parts.length !== 3) {
    return workDate;
  }
  const dateText = `${parts[0]}年${parts[1]}月${parts[2]}日`;
  const dow = dayOfWeek ? DAY_OF_WEEK_JP[dayOfWeek] : getDayOfWeekFromDate(workDate);
  return dow ? `${dateText} (${dow})` : dateText;
}

function getDayOfWeekFromDate(workDate: string): string {
  const parsed = new Date(`${workDate}T00:00:00`);
  if (Number.isNaN(parsed.getTime())) {
    return '';
  }
  const labels = ['日', '月', '火', '水', '木', '金', '土'];
  return labels[parsed.getDay()] ?? '';
}

function formatMinutesToHHmm(minutes: number | null | undefined): string {
  if (minutes === null || minutes === undefined) {
    return '--:--';
  }
  const safe = Math.max(0, minutes);
  const hours = Math.floor(safe / 60);
  const mins = safe % 60;
  return `${String(hours).padStart(2, '0')}:${String(mins).padStart(2, '0')}`;
}

const headerTitle = computed<string>(() => {
  const datePart = formatDateHeader(props.workDate, detail.value?.dayOfWeek);
  const namePart = detail.value?.fullname || props.fullname;
  return namePart ? `${datePart} ${namePart}` : datePart;
});

async function fetchDetail(workDate: string): Promise<void> {
  loading.value = true;
  detail.value = null;
  try {
    const res = await attendanceApi.getDailyLogByWorkDate(workDate);
    if (!res.exists || res.dailyId === null) {
      notifyError('対象の勤怠データが見つかりませんでした。');
      emit('not-found');
      emit('close');
      return;
    }
    detail.value = res;
  } catch (err) {
    if (err instanceof ApiClientError) {
      if (err.status === 401) {
        return;
      }
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        notifyError('対象の勤怠データが見つかりませんでした。');
        emit('not-found');
        emit('close');
        return;
      }
      notifyError(err.message || '勤怠詳細の取得に失敗しました。');
    } else {
      notifyError(err instanceof Error ? err.message : '勤怠詳細の取得に失敗しました。');
    }
    emit('close');
  } finally {
    loading.value = false;
  }
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.open) {
    emit('close');
  }
}

watch(
  () => [props.open, props.workDate] as const,
  ([isOpen, workDate]) => {
    if (isOpen) {
      window.addEventListener('keydown', handleKeydown);
      if (workDate) {
        void fetchDetail(workDate);
      }
    } else {
      window.removeEventListener('keydown', handleKeydown);
      detail.value = null;
    }
  },
  { immediate: true },
);

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown);
});
</script>

<template>
  <Teleport to="body">
    <div
      v-if="open"
      class="detail-modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="pop08-title"
      @click.self="emit('close')"
    >
      <div class="detail-modal">
        <header class="detail-modal__header">
          <h2 id="pop08-title" class="detail-modal__title">{{ headerTitle }}</h2>
          <button
            type="button"
            class="detail-modal__close"
            aria-label="閉じる"
            @click="emit('close')"
          >
            &times;
          </button>
        </header>

        <div class="detail-modal__body">
          <div v-if="loading" class="detail-modal__loading">
            <span class="detail-spinner" aria-hidden="true"></span>
            <span>読み込み中...</span>
          </div>

          <template v-else-if="detail">
            <!-- Block 1: 勤怠情報 -->
            <section class="info-card">
              <h3 class="info-card__title">勤怠情報</h3>
              <div class="info-grid">
                <div class="info-field">
                  <label class="info-field__label">出勤</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="detail.checkInTime ?? '--:--'"
                    readonly
                  />
                </div>
                <div class="info-field">
                  <label class="info-field__label">退勤</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="detail.checkOutTime ?? '--:--'"
                    readonly
                  />
                </div>
                <div class="info-field">
                  <label class="info-field__label">休憩</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="formatMinutesToHHmm(detail.breakMinutes)"
                    readonly
                  />
                </div>
                <div class="info-field">
                  <label class="info-field__label">時間内</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="formatMinutesToHHmm(detail.regularMinutes)"
                    readonly
                  />
                </div>
                <div class="info-field">
                  <label class="info-field__label">残業時間</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="formatMinutesToHHmm(detail.overtimeMinutes)"
                    readonly
                  />
                </div>
                <div class="info-field">
                  <label class="info-field__label">実労働時間</label>
                  <input
                    type="text"
                    class="readonly-box tabular-nums"
                    :value="formatMinutesToHHmm(detail.actualMinutes)"
                    readonly
                  />
                </div>
              </div>
            </section>

            <!-- Block 2: 作業詳細 -->
            <section class="info-card">
              <h3 class="info-card__title">作業詳細</h3>
              <div v-if="detail.details.length === 0" class="empty-details">
                作業詳細が登録されていません
              </div>
              <div v-else class="work-rows">
                <div class="work-row work-row--header">
                  <span>プロジェクト</span>
                  <span>作業内容</span>
                  <span class="work-col-time">作業時間</span>
                </div>
                <div
                  v-for="row in detail.details"
                  :key="row.logDetailId"
                  class="work-row"
                >
                  <input
                    type="text"
                    class="readonly-box"
                    :value="`${row.projectCode ?? ''} ${row.projectName ?? ''}`.trim()"
                    readonly
                  />
                  <input
                    type="text"
                    class="readonly-box"
                    :value="`${row.taskCode ?? ''} ${row.taskName ?? ''}`.trim()"
                    readonly
                  />
                  <input
                    type="text"
                    class="readonly-box readonly-box--center tabular-nums"
                    :value="formatMinutesToHHmm(row.effortMinutes)"
                    readonly
                  />
                </div>
              </div>
            </section>
          </template>
        </div>

        <footer class="detail-modal__footer">
          <BaseButton variant="secondary" @click="emit('close')">
            キャンセル
          </BaseButton>
        </footer>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.detail-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background-color: rgba(18, 40, 75, 0.45);
}

.detail-modal {
  width: 100%;
  max-width: 760px;
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  background-color: var(--color-surface, #ffffff);
  border: 1px solid var(--color-border, #d5e1ed);
  border-radius: var(--radius-lg, 12px);
  box-shadow: var(--shadow-lg, 0 12px 32px rgba(18, 40, 75, 0.18));
  overflow: hidden;
}

.detail-modal__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 24px;
  border-bottom: 1px solid var(--color-border, #d5e1ed);
}

.detail-modal__title {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 700;
  color: #12284b;
}

.detail-modal__close {
  border: none;
  background: transparent;
  color: var(--color-text-muted, #64748b);
  font-size: 1.5rem;
  line-height: 1;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: var(--radius-sm, 6px);
}

.detail-modal__close:hover {
  background-color: #f1f5f9;
  color: #12284b;
}

.detail-modal__body {
  padding: 20px 24px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-modal__loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 180px;
  color: var(--color-text-muted, #64748b);
}

.detail-spinner {
  width: 18px;
  height: 18px;
  border: 2px solid var(--color-border, #d5e1ed);
  border-top-color: var(--color-primary, #0055a0);
  border-radius: 50%;
  animation: pop08-spin 0.7s linear infinite;
}

@keyframes pop08-spin {
  to {
    transform: rotate(360deg);
  }
}

.info-card {
  padding: 16px;
  background-color: #ffffff;
  border: 1px solid var(--color-border, #d5e1ed);
  border-radius: 10px;
}

.info-card__title {
  margin: 0 0 12px;
  font-size: 0.95rem;
  font-weight: 700;
  color: #12284b;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px 16px;
}

.info-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.info-field__label {
  font-size: 0.82rem;
  font-weight: 600;
  color: var(--color-text-muted, #475569);
}

.readonly-box {
  width: 100%;
  height: 36px;
  padding: 0 10px;
  border: 1px solid var(--color-border, #d5e1ed);
  border-radius: var(--radius-sm, 6px);
  background-color: #f4f7fb;
  color: var(--color-text, #1e293b);
  font-size: 0.9rem;
  cursor: default;
  box-sizing: border-box;
}

.readonly-box:focus {
  outline: none;
}

.readonly-box--center {
  text-align: center;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.work-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.work-row {
  display: grid;
  grid-template-columns: 1.4fr 1.4fr 110px;
  gap: 10px;
  align-items: center;
}

.work-row--header {
  font-size: 0.82rem;
  font-weight: 600;
  color: var(--color-text-muted, #475569);
  padding: 0 2px;
}

.work-col-time {
  text-align: center;
}

.empty-details {
  padding: 16px;
  text-align: center;
  color: var(--color-text-muted, #64748b);
  font-size: 0.9rem;
}

.detail-modal__footer {
  display: flex;
  justify-content: flex-end;
  padding: 14px 24px;
  border-top: 1px solid var(--color-border, #d5e1ed);
}
</style>
