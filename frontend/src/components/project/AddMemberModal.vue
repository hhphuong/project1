<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { projectApi } from '@/api/projectApi';
import BaseButton from '@/components/common/BaseButton.vue';
import MemberSearchSelect from '@/components/project/MemberSearchSelect.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { SelectableUser } from '@/types/project';

/**
 * POP-03: Thêm thành viên vào Dự án (メンバーを追加). Chỉ manager của dự án, mở đè trên POP-02.
 * Chọn được nhiều nhân viên một lần (chip); gửi API-16 với 1..N phần tử `isManager = false`.
 * Thành công -> emit `added(projectId, addedCount)` (cha đóng popup, reload POP-02 / SCR-04, notifySuccess).
 */
interface Props {
  open: boolean;
  projectId: number | null;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'added', projectId: number, addedCount: number): void;
}>();

/** Khớp giới hạn `AddProjectMembersRequest.MAX_MEMBERS` của API-16. */
const MAX_MEMBERS_PER_REQUEST = 100;

const { notifyError } = useNotification();

const INPUT_ID = 'pop03-member-input';
const HELP_ID = 'pop03-member-help';
const ERROR_ID = 'pop03-member-error';

const users = ref<SelectableUser[]>([]);
const loadingUsers = ref<boolean>(false);
const loadError = ref<string | null>(null);
const selectedUserIds = ref<number[]>([]);
const fieldError = ref<string | null>(null);
const submitting = ref<boolean>(false);
let requestSeq = 0;

const selectedCount = computed<number>(() => selectedUserIds.value.length);

function resetState(): void {
  users.value = [];
  loadingUsers.value = false;
  loadError.value = null;
  selectedUserIds.value = [];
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

/** Gọi API-15. Trả true nếu tải thành công (danh sách `users` đã được cập nhật). */
async function loadUsers(): Promise<boolean> {
  if (!props.open || props.projectId === null) {
    return false;
  }
  const seq = ++requestSeq;
  loadingUsers.value = true;
  loadError.value = null;

  try {
    const result = await projectApi.getSelectableUsers(props.projectId);
    if (seq !== requestSeq || !props.open) {
      return false;
    }
    users.value = result;
    return true;
  } catch (err) {
    if (seq !== requestSeq || !props.open) {
      return false;
    }
    if (handleFatalError(err)) {
      return false;
    }
    if (
      err instanceof ApiClientError &&
      (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND')
    ) {
      notifyError('プロジェクトが見つかりませんでした。');
      emit('close');
      return false;
    }
    const message = '社員一覧の取得に失敗しました。';
    loadError.value = message;
    notifyError(message);
    return false;
  } finally {
    if (seq === requestSeq) {
      loadingUsers.value = false;
    }
  }
}

/**
 * Sau lỗi 409 / 404 của API-16: tải lại API-15 và bỏ khỏi lựa chọn những người không còn
 * thêm được (vừa trở thành thành viên, hoặc tài khoản đã bị xóa). Trả về tên account đã bỏ.
 */
async function pruneUnavailableSelections(): Promise<string[] | null> {
  const previousUsers = users.value;
  const reloaded = await loadUsers();
  if (!reloaded) {
    return null;
  }
  const availableIds = new Set(users.value.map((user) => user.userId));
  const removedIds = selectedUserIds.value.filter((id) => !availableIds.has(id));
  if (removedIds.length > 0) {
    selectedUserIds.value = selectedUserIds.value.filter((id) => availableIds.has(id));
  }
  return removedIds.map(
    (id) => previousUsers.find((user) => user.userId === id)?.userName ?? `ID ${id}`,
  );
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

watch(selectedCount, (count) => {
  if (count > 0) {
    fieldError.value = null;
  }
});

async function handleSubmit(): Promise<void> {
  if (submitting.value || props.projectId === null) {
    return;
  }
  if (selectedCount.value === 0) {
    fieldError.value = '社員を選択してください。';
    return;
  }
  if (selectedCount.value > MAX_MEMBERS_PER_REQUEST) {
    fieldError.value = `一度に追加できるのは${MAX_MEMBERS_PER_REQUEST}名までです。`;
    return;
  }

  const projectId = props.projectId;
  submitting.value = true;
  fieldError.value = null;

  try {
    const result = await projectApi.addMembers(projectId, {
      members: selectedUserIds.value.map((userId) => ({ userId, isManager: false })),
    });
    if (!props.open) {
      return;
    }
    emit('added', projectId, result.addedCount);
  } catch (err) {
    if (!props.open || handleFatalError(err)) {
      return;
    }
    // Lỗi 4xx/5xx: giữ nguyên các nhân viên đang chọn (trừ người không còn thêm được).
    if (err instanceof ApiClientError) {
      const isDuplicate = err.status === 409 || err.errorCode === 'DUPLICATE_PROJECT_MEMBER';
      const isNotFound = err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND';
      if (isDuplicate || isNotFound) {
        // All-or-nothing: không ai được thêm. Bỏ người không còn hợp lệ để bấm 追加 lại được ngay.
        const removedNames = await pruneUnavailableSelections();
        if (removedNames && removedNames.length > 0) {
          fieldError.value = `${removedNames.join('、')} は追加できないため、選択から外しました。もう一度「追加」を押してください。`;
        } else if (isDuplicate) {
          fieldError.value = '既にプロジェクトのメンバーである社員が含まれています。';
        } else {
          notifyError('プロジェクトまたは社員が見つかりませんでした。');
        }
        return;
      }
      if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
        fieldError.value = err.message || '入力内容が正しくありません。';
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
            v-model="selectedUserIds"
            :options="users"
            :input-id="INPUT_ID"
            :max-selected="MAX_MEMBERS_PER_REQUEST"
            :loading="loadingUsers"
            :disabled="submitting || loadError !== null"
            :invalid="fieldError !== null"
            :described-by="fieldError ? `${ERROR_ID} ${HELP_ID}` : HELP_ID"
          />

          <p v-if="fieldError" :id="ERROR_ID" class="form-error field-error" role="alert">
            {{ fieldError }}
          </p>
          <p :id="HELP_ID" class="field-help">
            プロジェクトに参加させる社員を選択してください（複数選択可）。
          </p>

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
          <span v-if="selectedCount > 0" class="submit-count">（{{ selectedCount }}名）</span>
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

.submit-count {
  font-variant-numeric: tabular-nums;
}

.modal-footer .submit-btn:hover:not(:disabled) {
  background-color: var(--color-brand-primary-hover);
}
</style>
