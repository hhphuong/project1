<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { reportApi } from '@/api/reportApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { ManHoursExportType, ManHoursMode } from '@/types/report';

interface Props {
  month: string;
  departmentId: number | null;
  userId: number | null;
  mode: ManHoursMode;
  tabLabel: string;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
}>();

const router = useRouter();
const { notifySuccess, notifyError } = useNotification();

const isExporting = ref(false);

const formattedMonth = computed(() => {
  const [y, m] = props.month.split('-');
  return y && m ? `${y}年${m}月` : props.month;
});

const exportFilename = computed(() => `manhours_${props.month.replace('-', '')}.csv`);

function toExportType(mode: ManHoursMode): ManHoursExportType {
  switch (mode) {
    case 'DEPARTMENT_TASK':
      return 'DEPT_TASK';
    case 'DEPARTMENT_PROJECT':
      return 'DEPT_PROJECT';
    default:
      return 'PROJECT_TASK';
  }
}

function handleClose() {
  if (isExporting.value) return;
  emit('close');
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    handleClose();
  }
}

function triggerFileDownload(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

async function handleConfirmExport() {
  if (isExporting.value) return;
  isExporting.value = true;
  try {
    const result = await reportApi.exportManHoursCsv({
      type: toExportType(props.mode),
      month: props.month,
      departmentId: props.departmentId,
      userId: props.userId,
    });
    triggerFileDownload(result.blob, result.filename);
    notifySuccess('CSVファイルを出力しました。');
    emit('close');
  } catch (err) {
    if (err instanceof ApiClientError) {
      if (err.status === 401 || err.errorCode === 'UNAUTHORIZED') {
        return;
      }
      if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
        notifyError('この操作を行う権限がありません。');
        emit('close');
        await router.push('/attendance');
        return;
      }
      if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
        notifyError('出力条件が正しくありません。条件を確認してください。');
        return;
      }
    }
    notifyError('CSVファイルの出力に失敗しました。');
  } finally {
    isExporting.value = false;
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown);
});

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown);
});
</script>

<template>
  <div
    class="modal-backdrop"
    role="dialog"
    aria-modal="true"
    aria-labelledby="pop06-title"
    @click.self="handleClose"
  >
    <div class="modal-card">
      <!-- Header -->
      <div class="modal-header">
        <div class="modal-title-group">
          <span class="modal-icon-box" aria-hidden="true">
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
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
              <polyline points="7 10 12 15 17 10" />
              <line x1="12" y1="15" x2="12" y2="3" />
            </svg>
          </span>
          <h2 id="pop06-title" class="modal-title">CSVファイル出力</h2>
        </div>

        <button
          type="button"
          class="modal-close-btn"
          aria-label="閉じる"
          :disabled="isExporting"
          @click="handleClose"
        >
          ×
        </button>
      </div>

      <!-- Body -->
      <div class="modal-body">
        <p class="confirm-question">CSVファイルを出力しますか？</p>
        <p class="confirm-desc">現在表示されている集計結果をCSVファイルとして出力します。</p>

        <div class="summary-card">
          <div class="summary-row">
            <span class="summary-label">対象年月</span>
            <span class="summary-value tabular-nums">{{ formattedMonth }}</span>
          </div>
          <div class="summary-row">
            <span class="summary-label">出力対象</span>
            <span class="summary-badge">{{ tabLabel }}</span>
          </div>
          <div class="summary-row">
            <span class="summary-label">ファイル形式</span>
            <span class="summary-value">CSV（Shift-JIS）</span>
          </div>
          <div class="summary-row">
            <span class="summary-label">ファイル名</span>
            <span class="filename-badge">{{ exportFilename }}</span>
          </div>
        </div>

        <div class="info-banner">
          <span class="info-icon" aria-hidden="true">i</span>
          <span class="info-text">CSVファイルを出力すると、ダウンロードが開始されます。</span>
        </div>
      </div>

      <!-- Footer -->
      <div class="modal-footer">
        <BaseButton
          variant="secondary"
          block
          :disabled="isExporting"
          @click="handleClose"
        >
          キャンセル
        </BaseButton>
        <BaseButton
          variant="primary"
          block
          :loading="isExporting"
          loading-text="出力中..."
          @click="handleConfirmExport"
        >
          <svg
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
          <span>CSV出力</span>
        </BaseButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background-color: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  z-index: 1000;
}

.modal-card {
  width: 100%;
  max-width: 460px;
  background-color: var(--color-surface, #ffffff);
  border-radius: 12px;
  box-shadow: 0 20px 25px -5px rgba(15, 23, 42, 0.15), 0 8px 10px -6px rgba(15, 23, 42, 0.1);
  overflow: hidden;
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 22px;
  border-bottom: 1px solid #e2e8f0;
}

.modal-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.modal-icon-box {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background-color: #ebf3fa;
  color: #0055a0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.modal-title {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 700;
  color: #12284b;
}

.modal-close-btn {
  width: 32px;
  height: 32px;
  border: none;
  background: transparent;
  border-radius: 6px;
  font-size: 1.35rem;
  line-height: 1;
  color: #64748b;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.modal-close-btn:hover:not(:disabled) {
  background-color: #f1f5f9;
  color: #12284b;
}

.modal-close-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.modal-body {
  padding: 20px 22px;
}

.confirm-question {
  margin: 0 0 6px;
  font-size: 0.975rem;
  font-weight: 700;
  color: #12284b;
}

.confirm-desc {
  margin: 0 0 16px;
  font-size: 0.85rem;
  color: #64748b;
}

.summary-card {
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 4px 16px;
  margin-bottom: 14px;
}

.summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid #e2e8f0;
  font-size: 0.875rem;
}

.summary-row:last-child {
  border-bottom: none;
}

.summary-label {
  color: #64748b;
  font-weight: 500;
  flex-shrink: 0;
}

.summary-value {
  color: #12284b;
  font-weight: 700;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.summary-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  background-color: #ffffff;
  border: 1px solid #d5e1ed;
  border-radius: 6px;
  color: #12284b;
  font-size: 0.825rem;
  font-weight: 700;
}

.filename-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  background-color: #ffffff;
  border: 1px solid #d5e1ed;
  border-radius: 6px;
  color: #0055a0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 0.825rem;
  font-weight: 600;
}

.info-banner {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  font-size: 0.8rem;
  color: #475569;
}

.info-icon {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 1.5px solid #64748b;
  color: #64748b;
  font-size: 0.72rem;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.modal-footer {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  padding: 14px 22px 20px;
}
</style>
