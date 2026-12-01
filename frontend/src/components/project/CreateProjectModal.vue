<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue';
import { projectApi } from '@/api/projectApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { CreateProjectResponse } from '@/types/project';

/**
 * POP-04: Thêm mới Dự án (プロジェクトを追加する). Chỉ MANAGER, mở từ SCR-04.
 * Thành công -> emit `created` (cha đóng popup, reload SCR-04 và notifySuccess).
 * Lỗi 4xx/5xx -> giữ nguyên dữ liệu đã nhập.
 */
interface Props {
  open: boolean;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'created', project: CreateProjectResponse): void;
}>();

/** Khớp DDL `projects`: project_name VARCHAR(75), project_code VARCHAR(20). */
const PROJECT_NAME_MAX_LENGTH = 75;
const PROJECT_CODE_MAX_LENGTH = 20;

type FieldKey = 'projectName' | 'projectCode';

const NAME_INPUT_ID = 'pop04-project-name';
const CODE_INPUT_ID = 'pop04-project-code';
const NAME_ERROR_ID = 'pop04-project-name-error';
const CODE_ERROR_ID = 'pop04-project-code-error';

const { notifyError } = useNotification();

const form = reactive<Record<FieldKey, string>>({ projectName: '', projectCode: '' });
const errors = reactive<Record<FieldKey, string | null>>({ projectName: null, projectCode: null });
const submitting = ref<boolean>(false);
const nameInputRef = ref<HTMLInputElement | null>(null);

function resetState(): void {
  form.projectName = '';
  form.projectCode = '';
  errors.projectName = null;
  errors.projectCode = null;
  submitting.value = false;
}

watch(
  () => props.open,
  (isOpen) => {
    resetState();
    if (isOpen) {
      void nextTick(() => nameInputRef.value?.focus());
    }
  },
  { immediate: true },
);

// Người dùng sửa lại ô đang lỗi -> xóa lỗi của ô đó.
watch(
  () => form.projectName,
  () => {
    errors.projectName = null;
  },
);
watch(
  () => form.projectCode,
  () => {
    errors.projectCode = null;
  },
);

function validateRequired(value: string, label: string, maxLength: number): string | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return `${label}を入力してください。`;
  }
  if (trimmed.length > maxLength) {
    return `${label}は${maxLength}文字以内で入力してください。`;
  }
  return null;
}

function validateForm(): boolean {
  errors.projectName = validateRequired(
    form.projectName,
    'プロジェクト名',
    PROJECT_NAME_MAX_LENGTH,
  );
  errors.projectCode = validateRequired(
    form.projectCode,
    'プロジェクトコード',
    PROJECT_CODE_MAX_LENGTH,
  );
  return errors.projectName === null && errors.projectCode === null;
}

/** Map lỗi từ BE vào đúng field. Trả true nếu đã hiển thị được ít nhất 1 lỗi theo field. */
function applyFieldErrors(details: Record<string, string> | undefined): boolean {
  if (!details) {
    return false;
  }
  let applied = false;
  (['projectName', 'projectCode'] as const).forEach((field) => {
    const message = details[field];
    if (message) {
      errors[field] = message;
      applied = true;
    }
  });
  return applied;
}

function handleSubmitError(err: unknown): void {
  if (!(err instanceof ApiClientError)) {
    notifyError('プロジェクトの追加に失敗しました。');
    return;
  }
  // 401 đã được axiosClient xử lý (xóa token + về /login).
  if (err.status === 401) {
    return;
  }
  if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
    notifyError('プロジェクトを追加する権限がありません。');
    emit('close');
    return;
  }
  if (err.status === 409 || err.errorCode === 'DUPLICATE_PROJECT_CODE') {
    errors.projectCode = 'このプロジェクトコードは既に使用されています。';
    return;
  }
  if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
    if (!applyFieldErrors(err.details)) {
      notifyError(err.message || '入力内容が正しくありません。');
    }
    return;
  }
  notifyError('プロジェクトの追加に失敗しました。');
}

async function handleSubmit(): Promise<void> {
  if (submitting.value || !validateForm()) {
    return;
  }

  submitting.value = true;
  try {
    const created = await projectApi.createProject({
      projectName: form.projectName.trim(),
      projectCode: form.projectCode.trim(),
    });
    if (props.open) {
      emit('created', created);
    }
  } catch (err) {
    if (props.open) {
      handleSubmitError(err);
    }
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
    aria-labelledby="pop04-modal-title"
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
              <path
                d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"
              />
              <line x1="12" y1="11" x2="12" y2="17" />
              <line x1="9" y1="14" x2="15" y2="14" />
            </svg>
          </span>
          <h2 id="pop04-modal-title" class="modal-title">プロジェクトを追加する</h2>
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
          <label :for="NAME_INPUT_ID" class="field-label">
            <span>プロジェクト名：</span>
            <span class="required-badge">必須</span>
          </label>
          <input
            :id="NAME_INPUT_ID"
            ref="nameInputRef"
            v-model="form.projectName"
            type="text"
            :class="['form-input', { 'is-invalid': errors.projectName }]"
            placeholder="例：勤怠管理システム開発"
            :maxlength="PROJECT_NAME_MAX_LENGTH"
            autocomplete="off"
            :disabled="submitting"
            :aria-invalid="errors.projectName !== null"
            :aria-describedby="errors.projectName ? NAME_ERROR_ID : undefined"
          />
          <p
            v-if="errors.projectName"
            :id="NAME_ERROR_ID"
            class="form-error field-error"
            role="alert"
          >
            {{ errors.projectName }}
          </p>
        </div>

        <div class="form-group field">
          <label :for="CODE_INPUT_ID" class="field-label">
            <span>プロジェクトコード：</span>
            <span class="required-badge">必須</span>
          </label>
          <input
            :id="CODE_INPUT_ID"
            v-model="form.projectCode"
            type="text"
            :class="['form-input', { 'is-invalid': errors.projectCode }]"
            placeholder="例：BBC123"
            :maxlength="PROJECT_CODE_MAX_LENGTH"
            autocomplete="off"
            :disabled="submitting"
            :aria-invalid="errors.projectCode !== null"
            :aria-describedby="errors.projectCode ? CODE_ERROR_ID : undefined"
          />
          <p
            v-if="errors.projectCode"
            :id="CODE_ERROR_ID"
            class="form-error field-error"
            role="alert"
          >
            {{ errors.projectCode }}
          </p>
        </div>

        <div class="form-actions">
          <BaseButton variant="secondary" :disabled="submitting" @click="handleClose">
            キャンセル
          </BaseButton>
          <BaseButton
            class="submit-btn"
            type="submit"
            variant="primary"
            :loading="submitting"
            loading-text="追加中..."
          >
            <span aria-hidden="true">＋</span>
            <span>追加する</span>
          </BaseButton>
        </div>
      </div>
    </form>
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

/* Body */
.modal-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 24px 20px 28px;
  overflow-y: auto;
}

.field {
  margin-bottom: 0;
}

/* Thiết kế POP-04: nhãn bên trái, badge 必須 bên phải cùng hàng. */
.field-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.required-badge {
  display: inline-flex;
  align-items: center;
  padding: 1px 6px;
  border-radius: 4px;
  background-color: var(--color-brand-primary);
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
}

.form-input.is-invalid {
  border-color: var(--color-danger);
}

.field-error {
  margin: 0;
  font-size: 12px;
}

/* Nút bấm nằm cuối form (theo thiết kế, không tách footer xám). */
.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 4px;
}

.form-actions .submit-btn {
  border-radius: 8px;
  background-color: var(--color-brand-primary);
  font-weight: 500;
}

.form-actions .submit-btn:hover:not(:disabled) {
  background-color: var(--color-brand-primary-hover);
}
</style>
