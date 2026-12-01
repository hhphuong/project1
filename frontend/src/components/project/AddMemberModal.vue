<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { projectApi } from '@/api/projectApi';
import BaseButton from '@/components/common/BaseButton.vue';
import MemberSearchSelect from '@/components/project/MemberSearchSelect.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { SelectableUser } from '@/types/project';

/**
 * POP-03: Thêm thành viên vào Dự án (メンバーを追加). Chỉ MANAGER, mở đè trên POP-02.
 * Thành công -> emit `added` (cha đóng popup, reload POP-02 / SCR-04 và notifySuccess).
 */
interface Props {
  open: boolean;
  projectId: number | null;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'added', projectId: number): void;
}>();

const { notifyError } = useNotification();

const INPUT_ID = 'pop03-member-input';
const HELP_ID = 'pop03-member-help';
const ERROR_ID = 'pop03-member-error';

const users = ref<SelectableUser[]>([]);
const loadingUsers = ref<boolean>(false);
const loadError = ref<string | null>(null);
const selectedUserId = ref<number | null>(null);
const fieldError = ref<string | null>(null);
const submitting = ref<boolean>(false);
let requestSeq = 0;

function resetState(): void {
  users.value = [];
  loadingUsers.value = false;
  loadError.value = null;
  selectedUserId.value = null;
  fieldError.value = null;
  submitting.value = false;
}

/** 403 / 404 khi đang mở popup -> báo lỗi và đóng. Trả true nếu đã xử lý. */
function handleFatalError(err: unknown): boolean {
  if (!(err instanceof ApiClientError)) {
    return false;
  }
  // 401 đã được axiosClient xử lý (xóa token + về /login).
  if (err.status === 401) {
    return true;
  }
  if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
    notifyError('メンバーを追加する権限がありません。');
    emit('close');
    return true;
  }
  return false;
}

async function loadUsers(): Promise<void> {
  if (!props.open || props.projectId === null) {
    return;
  }
  const seq = ++requestSeq;
  loadingUsers.value = true;
  loadError.value = null;

  try {
    const result = await projectApi.getSelectableUsers(props.projectId);
    if (seq !== requestSeq || !props.open) {
      return;
    }
    users.value = result;
  } catch (err) {
    if (seq !== requestSeq || !props.open) {
      return;
    }
    if (handleFatalError(err)) {
      return;
    }
    if (
      err instanceof ApiClientError &&
      (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND')
    ) {
      notifyError('プロジェクトが見つかりませんでした。');
      emit('close');
      return;
    }
    const message = '社員一覧の取得に失敗しました。';
    loadError.value = message;
    notifyError(message);
  } finally {
    if (seq === requestSeq) {
      loadingUsers.value = false;
    }
  }
}

watch(
  () => [props.open, props.projectId] as const,
  ([isOpen]) => {
    requestSeq += 1;
    resetState();
    if (isOpen) {
      void loadUsers();
    }
  },
  { immediate: true },
);

watch(selectedUserId, (value) => {
  if (value !== null) {
    fieldError.value = null;
  }
});

async function handleSubmit(): Promise<void> {
  if (submitting.value || props.projectId === null) {
    return;
  }
  if (selectedUserId.value === null) {
    fieldError.value = '社員を選択してください。';
    return;
  }

  const projectId = props.projectId;
  submitting.value = true;
  fieldError.value = null;

  try {
    await projectApi.addMembers(projectId, {
      members: [{ userId: selectedUserId.value, isManager: false }],
    });
    if (!props.open) {
      return;
    }
    emit('added', projectId);
  } catch (err) {
    if (!props.open || handleFatalError(err)) {
      return;
    }
    // Lỗi 4xx/5xx: giữ nguyên nhân viên đang chọn.
    if (err instanceof ApiClientError) {
      if (err.status === 409 || err.errorCode === 'DUPLICATE_PROJECT_MEMBER') {
        fieldError.value = 'この社員は既にプロジェクトのメンバーです。';
        return;
      }
      if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
        fieldError.value = err.message || '入力内容が正しくありません。';
        return;
      }
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        notifyError('プロジェクトまたは社員が見つかりませんでした。');
        return;
      }
    }
    notifyError('メンバーの追加に失敗しました。');
  } finally {
    submitting.value = false;
  }
}

function handleClose(): void {
  if (submitting.value) {
    return;
  }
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
    aria-labelledby="pop03-modal-title"
    @click.self="handleClose"
  >
    <form class="modal-card" novalidate @submit.prevent="handleSubmit">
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
              <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
              <circle cx="9" cy="7" r="4" />
              <line x1="19" y1="8" x2="19" y2="14" />
              <line x1="22" y1="11" x2="16" y2="11" />
            </svg>
          </span>
          <h2 id="pop03-modal-title" class="modal-title">メンバーを追加</h2>
        </div>

        <button
          type="button"
          class="modal-close-btn"
          aria-label="閉じる"
          title="閉じる"
          :disabled="submitting"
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
        <div class="form-group field">
          <label :for="INPUT_ID" class="field-label">
            <span>社員</span>
            <span class="required-mark" aria-hidden="true">*</span>
            <span class="sr-only">（必須）</span>
          </label>

          <MemberSearchSelect
            v-model="selectedUserId"
            :options="users"
            :input-id="INPUT_ID"
            :loading="loadingUsers"
            :disabled="submitting || loadError !== null"
            :invalid="fieldError !== null"
            :described-by="fieldError ? `${ERROR_ID} ${HELP_ID}` : HELP_ID"
          />

          <p v-if="fieldError" :id="ERROR_ID" class="form-error field-error" role="alert">
            {{ fieldError }}
          </p>
          <p :id="HELP_ID" class="field-help">プロジェクトに参加させる社員を選択してください。</p>

          <div v-if="loadError" class="load-error">
            <span>{{ loadError }}</span>
            <BaseButton variant="secondary" @click="loadUsers">再読み込み</BaseButton>
          </div>
        </div>
      </div>

      <footer class="modal-footer">
        <BaseButton variant="secondary" :disabled="submitting" @click="handleClose">
          キャンセル
        </BaseButton>
        <BaseButton
          class="submit-btn"
          type="submit"
          variant="primary"
          :loading="submitting"
          loading-text="追加中..."
          :disabled="loadingUsers"
        >
          <span aria-hidden="true">＋</span>
          <span>追加</span>
        </BaseButton>
      </footer>
    </form>
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  /* Đè lên POP-02 (z-index: 100). */
  z-index: 110;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background-color: var(--color-modal-overlay);
}

.modal-card {
  width: 100%;
  max-width: 460px;
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  margin: 0;
  background-color: #ffffff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  color: var(--color-ams-text);
}

/* Header */
.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 20px 16px;
  border-bottom: 1px solid var(--color-ams-border);
  flex-shrink: 0;
}

.modal-title-group {
  display: flex;
  align-items: center;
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

.modal-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-deep-ocean);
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

.modal-close-btn:hover:not(:disabled) {
  background-color: var(--color-ams-surface);
  color: var(--color-ams-text);
}

.modal-close-btn:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

/* Body: không đặt overflow để dropdown của ô chọn không bị cắt. */
.modal-body {
  padding: 20px;
}

.field {
  margin-bottom: 0;
}

.field-label {
  display: inline-flex;
  align-items: baseline;
  gap: 2px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

/* Trường bắt buộc: dấu * đỏ (chỉ để nhìn) + chữ ẩn `（必須）` cho trình đọc màn hình. */
.required-mark {
  color: var(--color-danger);
  font-weight: 700;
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

.field-error {
  margin: 0;
  font-size: 12px;
}

.field-help {
  margin: 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

.load-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  color: var(--color-danger);
}

/* Footer */
.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 20px;
  border-top: 1px solid var(--color-ams-border);
  background-color: var(--color-ams-surface);
  border-radius: 0 0 var(--radius-lg) var(--radius-lg);
  flex-shrink: 0;
}

.modal-footer .submit-btn {
  border-radius: 8px;
  background-color: var(--color-brand-primary);
  font-weight: 500;
}

.modal-footer .submit-btn:hover:not(:disabled) {
  background-color: var(--color-brand-primary-hover);
}
</style>
