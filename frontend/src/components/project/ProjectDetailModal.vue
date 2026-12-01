<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { projectApi } from '@/api/projectApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { ProjectDetailResponse } from '@/types/project';

/**
 * POP-02: Chi tiết Dự án & Thành viên (プロジェクト詳細).
 * Dùng chung cho STAFF và MANAGER; nút `+ メンバー追加` chỉ hiện khi API trả canAddMember = true.
 */
interface Props {
  open: boolean;
  projectId: number | null;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'add-member', projectId: number): void;
}>();

const { notifyError } = useNotification();

const loading = ref<boolean>(false);
const errorMessage = ref<string | null>(null);
const detail = ref<ProjectDetailResponse | null>(null);
let requestSeq = 0;

/** Chữ đầu của từ đầu + chữ đầu của từ cuối ("NGUYEN VAN A" -> "NA"); tên 1 từ -> 2 ký tự đầu. */
function getInitials(fullname: string | null | undefined): string {
  const words = (fullname ?? '').trim().split(/\s+/).filter((word) => word.length > 0);
  if (words.length === 0) {
    return '?';
  }
  if (words.length === 1) {
    return Array.from(words[0]).slice(0, 2).join('').toUpperCase();
  }
  const first = Array.from(words[0])[0] ?? '';
  const last = Array.from(words[words.length - 1])[0] ?? '';
  return `${first}${last}`.toUpperCase();
}

async function fetchDetail(): Promise<void> {
  if (!props.open || props.projectId === null) {
    return;
  }

  const seq = ++requestSeq;
  loading.value = true;
  errorMessage.value = null;
  detail.value = null;

  try {
    const response = await projectApi.getProjectDetail(props.projectId);
    if (seq !== requestSeq || !props.open) {
      return;
    }
    detail.value = response;
  } catch (err) {
    if (seq !== requestSeq || !props.open) {
      return;
    }

    if (err instanceof ApiClientError) {
      // 401 đã được axiosClient xử lý (xóa token + về /login).
      if (err.status === 401) {
        return;
      }
      if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
        notifyError('このプロジェクトを閲覧する権限がありません。');
        emit('close');
        return;
      }
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        notifyError('プロジェクトが見つかりませんでした。');
        emit('close');
        return;
      }
    }

    const message = 'プロジェクト詳細の取得に失敗しました。';
    errorMessage.value = message;
    notifyError(message);
  } finally {
    if (seq === requestSeq) {
      loading.value = false;
    }
  }
}

watch(
  () => [props.open, props.projectId] as const,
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

function handleAddMember(): void {
  if (detail.value) {
    emit('add-member', detail.value.projectId);
  }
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
    aria-labelledby="pop02-modal-title"
    @click.self="handleClose"
  >
    <div class="modal-card">
      <header class="modal-header">
        <div class="modal-title-group">
          <span class="modal-title-icon" aria-hidden="true">
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path
                d="M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z"
              />
            </svg>
          </span>
          <div class="modal-title-text">
            <h2 id="pop02-modal-title" class="modal-title">
              {{ detail?.projectName ?? 'プロジェクト詳細' }}
            </h2>
            <span v-if="detail" class="project-code-pill">
              <span class="project-code-pill__label">プロジェクトコード：</span>
              <span class="project-code-pill__value">{{ detail.projectCode }}</span>
            </span>
          </div>
        </div>

        <button
          type="button"
          class="modal-close-btn"
          aria-label="閉じる"
          title="閉じる"
          @click="handleClose"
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
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </header>

      <div class="modal-body">
        <hr class="section-divider" />

        <div v-if="loading" class="modal-state" role="status" aria-live="polite">
          <span class="spinner" aria-hidden="true" />
          <span>読み込み中です...</span>
        </div>

        <div v-else-if="errorMessage" class="modal-state modal-state--error">
          <p class="error-text">{{ errorMessage }}</p>
          <BaseButton variant="secondary" @click="fetchDetail">再読み込み</BaseButton>
        </div>

        <template v-else-if="detail">
          <div class="member-toolbar">
            <div class="member-toolbar__title">
              <h3 class="member-heading">メンバーリスト</h3>
              <span class="count-pill">{{ detail.members.length }}名</span>
            </div>
            <button
              v-if="detail.canAddMember"
              type="button"
              class="add-member-btn"
              @click="handleAddMember"
            >
              <span aria-hidden="true">＋</span>
              <span>メンバー追加</span>
            </button>
          </div>

          <p v-if="detail.members.length === 0" class="empty-members">
            メンバーがいません
          </p>

          <ul v-else class="member-list">
            <li v-for="member in detail.members" :key="member.userId" class="member-row">
              <span class="member-avatar" aria-hidden="true">
                {{ getInitials(member.fullname) }}
              </span>
              <span class="member-name">{{ member.fullname }}</span>
              <span class="role-badge">
                {{ member.isManager ? 'マネージャー' : 'メンバー' }}
              </span>
            </li>
          </ul>
        </template>
      </div>

      <footer class="modal-footer">
        <BaseButton variant="secondary" @click="handleClose">閉じる</BaseButton>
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
  padding: 16px;
  background-color: var(--color-modal-overlay);
}

.modal-card {
  width: 100%;
  max-width: 420px;
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  background-color: #ffffff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  color: var(--color-ams-text);
}

/* Header */
.modal-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 20px 0;
  flex-shrink: 0;
}

.modal-title-group {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  min-width: 0;
}

.modal-title-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background-color: #ebf3fa;
  color: var(--color-deep-ocean);
  flex-shrink: 0;
}

.modal-title-text {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  min-width: 0;
}

.modal-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  line-height: 1.3;
  color: var(--color-deep-ocean);
  word-break: break-word;
}

.project-code-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  border: 1px solid var(--color-ams-border);
  border-radius: 999px;
  background-color: var(--color-ams-surface);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.project-code-pill__label {
  color: var(--color-ams-text);
}

.project-code-pill__value {
  color: var(--color-brand-primary);
  font-weight: 500;
}

.modal-close-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-disabled);
  cursor: pointer;
  flex-shrink: 0;
}

.modal-close-btn:hover {
  background-color: var(--color-ams-surface);
  color: var(--color-ams-text);
}

/* Body */
.modal-body {
  padding: 16px 20px 20px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.section-divider {
  margin: 0;
  border: none;
  border-top: 1px solid var(--color-ams-border);
}

.member-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.member-toolbar__title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.member-heading {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.count-pill {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 999px;
  background-color: #ebf3fa;
  color: var(--color-brand-primary);
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.add-member-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 10px;
  border: 1px solid var(--color-brand-primary);
  border-radius: 6px;
  background-color: #f2f7fc;
  color: var(--color-brand-primary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.add-member-btn:hover {
  background-color: #e3eef8;
}

.member-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border: 1px solid var(--color-ams-border);
  border-radius: 8px;
  overflow: hidden;
}

.member-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
}

.member-row + .member-row {
  border-top: 1px solid var(--color-ams-border);
}

.member-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 999px;
  background-color: #e3eef8;
  color: var(--color-deep-ocean);
  font-size: 11px;
  font-weight: 700;
  flex-shrink: 0;
}

.member-name {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-deep-ocean);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-badge {
  display: inline-flex;
  align-items: center;
  padding: 3px 8px;
  border: 1px solid #b7d3ec;
  border-radius: 4px;
  background-color: #f2f7fc;
  color: var(--color-brand-primary);
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
  flex-shrink: 0;
}

.empty-members {
  margin: 0;
  padding: 20px 12px;
  border: 1px dashed var(--color-ams-border);
  border-radius: 8px;
  text-align: center;
  font-size: 13px;
  color: var(--color-text-muted);
}

/* States */
.modal-state {
  min-height: 140px;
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

/* Footer */
.modal-footer {
  display: flex;
  justify-content: flex-end;
  padding: 12px 20px;
  border-top: 1px solid var(--color-ams-border);
  background-color: var(--color-ams-surface);
  flex-shrink: 0;
}
</style>
