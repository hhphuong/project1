<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { projectApi } from '@/api/projectApi';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type {
  CreateProjectResponse,
  EditableProject,
  ProjectDetailResponse,
  ProjectMember,
} from '@/types/project';

/**
 * POP-02: Chi tiết Dự án & Thành viên (プロジェクト詳細).
 * Dùng chung cho STAFF và MANAGER. MANAGER xem mọi dự án; chỉ manager của dự án
 * (canAddMember = canManageProject = true) mới thấy `+ メンバー追加` và nút gỡ thành viên.
 * Manager của dự án (canManageProject) thấy thêm `編集` (POP-04 chế độ sửa, API-18)
 * và `プロジェクトを終了` / `再開` (API-19).
 */
interface Props {
  open: boolean;
  projectId: number | null;
  /** true khi có popup con (POP-03) đang mở đè -> phím Esc chỉ đóng popup con. */
  suspendEscape?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
  suspendEscape: false,
});

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'add-member', projectId: number): void;
  (e: 'member-removed', projectId: number): void;
  (e: 'edit', project: EditableProject): void;
  (e: 'status-changed', project: CreateProjectResponse): void;
}>();

const { notifyError, notifySuccess } = useNotification();
const { user: authUser } = storeToRefs(useAuthStore());
const currentUserId = computed<number | null>(() => authUser.value?.userId ?? null);

const loading = ref<boolean>(false);
const errorMessage = ref<string | null>(null);
const detail = ref<ProjectDetailResponse | null>(null);
let requestSeq = 0;

/** API-17: thành viên đang chờ xác nhận gỡ (null = hộp xác nhận đang đóng). */
const removeTarget = ref<ProjectMember | null>(null);
const removing = ref<boolean>(false);

/** API-19: thao tác đang chờ xác nhận (null = hộp xác nhận đang đóng). */
type StatusAction = 'close' | 'reopen';
const statusAction = ref<StatusAction | null>(null);
const changingStatus = ref<boolean>(false);
const busy = computed<boolean>(() => removing.value || changingStatus.value);

/** Bảng màu avatar; chọn theo userId để cùng một người luôn cùng màu. */
const AVATAR_TONES = [
  'tone-blue',
  'tone-green',
  'tone-amber',
  'tone-pink',
  'tone-violet',
  'tone-slate',
] as const;

function avatarTone(userId: number): string {
  return AVATAR_TONES[Math.abs(userId) % AVATAR_TONES.length];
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
      removeTarget.value = null;
      removing.value = false;
      statusAction.value = null;
      changingStatus.value = false;
    }
  },
  { immediate: true },
);

function handleClose(): void {
  if (busy.value) {
    return;
  }
  removeTarget.value = null;
  statusAction.value = null;
  emit('close');
}

/**
 * Nút gỡ chỉ hiện cho manager của dự án (canAddMember), không áp dụng cho thành viên là manager dự án
 * và không áp dụng cho chính mình (BE chặn bằng 403 / 400).
 */
function canRemove(member: ProjectMember): boolean {
  return !!detail.value?.canAddMember && !member.isManager && member.userId !== currentUserId.value;
}

function openRemoveConfirm(member: ProjectMember): void {
  if (canRemove(member)) {
    removeTarget.value = member;
  }
}

function cancelRemove(): void {
  if (!removing.value) {
    removeTarget.value = null;
  }
}

async function confirmRemove(): Promise<void> {
  const target = removeTarget.value;
  const projectId = detail.value?.projectId;
  if (!target || projectId === undefined || removing.value) {
    return;
  }

  removing.value = true;
  try {
    await projectApi.removeMember(projectId, target.userId);
    notifySuccess(`${target.userName}さんをプロジェクトから外しました。`);
    removeTarget.value = null;
    emit('member-removed', projectId);
    void fetchDetail();
  } catch (err) {
    if (err instanceof ApiClientError) {
      // 401 đã được axiosClient xử lý (xóa token + về /login).
      if (err.status === 401) {
        return;
      }
      removeTarget.value = null;
      if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
        notifyError('メンバーを外す権限がありません。');
        return;
      }
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        // Đã bị gỡ ở nơi khác hoặc dự án không còn -> tải lại danh sách.
        notifyError('このメンバーは既にプロジェクトから外れています。');
        void fetchDetail();
        return;
      }
      if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
        notifyError(err.message || 'このメンバーは外せません。');
        return;
      }
    }
    removeTarget.value = null;
    notifyError('メンバーを外せませんでした。');
  } finally {
    removing.value = false;
  }
}

function handleAddMember(): void {
  // Dự án đã kết thúc không được thêm thành viên (BE cũng chặn bằng 400).
  if (detail.value && detail.value.isActive) {
    emit('add-member', detail.value.projectId);
  }
}

/** Manager dự án bấm `編集` -> cha mở POP-04 chế độ sửa (chỉ khi dự án đang hoạt động). */
function handleEdit(): void {
  const current = detail.value;
  if (!current || !current.canManageProject || !current.isActive) {
    return;
  }
  emit('edit', {
    projectId: current.projectId,
    projectCode: current.projectCode,
    projectName: current.projectName,
    canEditProjectCode: current.canEditProjectCode,
  });
}

function openStatusConfirm(action: StatusAction): void {
  if (detail.value?.canManageProject) {
    statusAction.value = action;
  }
}

function cancelStatusChange(): void {
  if (!changingStatus.value) {
    statusAction.value = null;
  }
}

async function confirmStatusChange(): Promise<void> {
  const action = statusAction.value;
  const projectId = detail.value?.projectId;
  if (!action || projectId === undefined || changingStatus.value) {
    return;
  }

  changingStatus.value = true;
  try {
    const updated = await projectApi.updateProjectStatus(projectId, action === 'reopen');
    notifySuccess(
      action === 'close' ? 'プロジェクトを終了しました。' : 'プロジェクトを再開しました。',
    );
    statusAction.value = null;
    emit('status-changed', updated);
    void fetchDetail();
  } catch (err) {
    if (err instanceof ApiClientError) {
      // 401 đã được axiosClient xử lý (xóa token + về /login).
      if (err.status === 401) {
        return;
      }
      statusAction.value = null;
      if (err.status === 404 || err.errorCode === 'RESOURCE_NOT_FOUND') {
        notifyError('プロジェクトが見つかりませんでした。');
        emit('close');
        return;
      }
      if (err.status === 403 || err.errorCode === 'FORBIDDEN_ACCESS') {
        notifyError('プロジェクトの状態を変更する権限がありません。');
        void fetchDetail();
        return;
      }
      if (err.status === 400 || err.errorCode === 'VALIDATION_ERROR') {
        // Trạng thái đã được đổi ở nơi khác -> tải lại để hiển thị đúng.
        notifyError(err.message || 'プロジェクトの状態を変更できませんでした。');
        void fetchDetail();
        return;
      }
    }
    statusAction.value = null;
    notifyError('プロジェクトの状態を変更できませんでした。');
  } finally {
    changingStatus.value = false;
  }
}

function handleEscapeKey(event: KeyboardEvent): void {
  if (event.key !== 'Escape' || !props.open || props.suspendEscape) {
    return;
  }
  // Hộp xác nhận đang mở -> Esc chỉ đóng hộp xác nhận.
  if (removeTarget.value) {
    cancelRemove();
    return;
  }
  if (statusAction.value) {
    cancelStatusChange();
    return;
  }
  handleClose();
}

/**
 * Tooltip họ tên (fullname) khi hover/focus vào account.
 * Tự vẽ bằng position: fixed (không bị .member-list overflow cắt mất),
 * thay cho thuộc tính title vốn hiển thị không ổn định trên một số trình duyệt.
 */
interface NameTooltip {
  text: string;
  top: number;
  left: number;
}
const nameTooltip = ref<NameTooltip | null>(null);

function showNameTooltip(event: Event, fullname: string | null | undefined): void {
  if (!fullname) return;
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect();
  nameTooltip.value = { text: fullname, top: rect.bottom + 6, left: rect.left };
}

function hideNameTooltip(): void {
  nameTooltip.value = null;
}

/** Gọi lại API-13 (VD: sau khi POP-03 thêm thành viên thành công). */
function reload(): Promise<void> {
  return fetchDetail();
}

defineExpose({ reload });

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
            <!-- Badge trạng thái đặt ngay sau tên dự án -->
            <div class="title-row">
              <h2 id="pop02-modal-title" class="modal-title">
                {{ detail?.projectName ?? 'プロジェクト詳細' }}
              </h2>
              <template v-if="detail">
                <span v-if="detail.isActive" class="badge badge-success status-badge">稼働中</span>
                <span v-else class="badge badge-muted status-badge">終了</span>
              </template>
            </div>
            <span v-if="detail" class="project-code-pill">
              <span class="project-code-pill__label">プロジェクトコード：</span>
              <span class="project-code-pill__value">{{ detail.projectCode }}</span>
            </span>
          </div>
        </div>

        <!-- Góc trên bên phải. API-18: chỉ manager của dự án, dự án đang hoạt động. -->
        <div v-if="detail?.canManageProject && detail.isActive && !loading" class="header-actions">
          <button type="button" class="edit-btn" :disabled="busy" @click="handleEdit">
            <svg
              width="14"
              height="14"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
              aria-hidden="true"
            >
              <path d="M12 20h9" />
              <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z" />
            </svg>
            <span>編集</span>
          </button>
        </div>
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
              :disabled="!detail.isActive"
              :title="
                detail.isActive ? undefined : '終了したプロジェクトにはメンバーを追加できません。'
              "
              @click="handleAddMember"
            >
              <span aria-hidden="true">＋</span>
              <span>メンバー追加</span>
            </button>
          </div>

          <p v-if="detail.members.length === 0" class="empty-members">メンバーがいません</p>

          <ul v-else class="member-list" @scroll="hideNameTooltip">
            <li v-for="member in detail.members" :key="member.userId" class="member-row">
              <span :class="['member-avatar', avatarTone(member.userId)]" aria-hidden="true">
                <svg
                  width="16"
                  height="16"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2" />
                  <circle cx="12" cy="7" r="4" />
                </svg>
              </span>
              <span class="member-name">
                <span
                  class="member-name-text"
                  tabindex="0"
                  :aria-label="`${member.userName}（${member.fullname}）`"
                  @mouseenter="showNameTooltip($event, member.fullname)"
                  @mouseleave="hideNameTooltip"
                  @focus="showNameTooltip($event, member.fullname)"
                  @blur="hideNameTooltip"
                  >{{ member.userName }}</span
                >
              </span>
              <span class="role-badge">
                {{ member.isManager ? 'マネージャー' : 'メンバー' }}
              </span>
              <button
                v-if="canRemove(member)"
                type="button"
                class="remove-member-btn"
                :aria-label="`${member.userName}をプロジェクトから外す`"
                :title="`${member.userName}をプロジェクトから外す`"
                @click="openRemoveConfirm(member)"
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
                  <path d="M3 6h18" />
                  <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                  <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                  <line x1="10" y1="11" x2="10" y2="17" />
                  <line x1="14" y1="11" x2="14" y2="17" />
                </svg>
              </button>
            </li>
          </ul>
          <div
            v-if="nameTooltip"
            class="name-tooltip"
            role="tooltip"
            :style="{ top: `${nameTooltip.top}px`, left: `${nameTooltip.left}px` }"
          >
            {{ nameTooltip.text }}
          </div>
        </template>
      </div>

      <footer class="modal-footer">
        <!-- API-19: chỉ manager của dự án -->
        <div v-if="detail?.canManageProject && !loading" class="project-actions">
          <button
            v-if="detail.isActive"
            type="button"
            class="action-danger"
            :disabled="busy"
            @click="openStatusConfirm('close')"
          >
            プロジェクトを終了
          </button>
          <button
            v-else
            type="button"
            class="action-outline"
            :disabled="busy"
            @click="openStatusConfirm('reopen')"
          >
            再開
          </button>
        </div>

        <BaseButton variant="secondary" :disabled="busy" @click="handleClose">閉じる</BaseButton>
      </footer>
    </div>

    <!-- API-17: hộp xác nhận gỡ thành viên (đè lên POP-02) -->
    <div v-if="removeTarget" class="confirm-overlay" @click.self="cancelRemove">
      <div
        class="confirm-card"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="pop02-remove-title"
        aria-describedby="pop02-remove-desc"
      >
        <h3 id="pop02-remove-title" class="confirm-title">メンバーを外す</h3>
        <p id="pop02-remove-desc" class="confirm-text">
          <strong>{{ removeTarget.userName }}</strong>さんをプロジェクトから外しますか？
        </p>
        <p class="confirm-note">外したメンバーは「＋ メンバー追加」から再度追加できます。</p>
        <div class="confirm-actions">
          <BaseButton variant="secondary" :disabled="removing" @click="cancelRemove">
            キャンセル
          </BaseButton>
          <BaseButton
            variant="danger"
            :loading="removing"
            loading-text="処理中..."
            @click="confirmRemove"
          >
            外す
          </BaseButton>
        </div>
      </div>
    </div>

    <!-- API-19: hộp xác nhận kết thúc / mở lại dự án (đè lên POP-02) -->
    <div v-if="statusAction" class="confirm-overlay" @click.self="cancelStatusChange">
      <div
        class="confirm-card"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="pop02-status-title"
        aria-describedby="pop02-status-desc"
      >
        <h3 id="pop02-status-title" class="confirm-title">
          {{ statusAction === 'close' ? 'プロジェクトを終了' : 'プロジェクトを再開' }}
        </h3>
        <p id="pop02-status-desc" class="confirm-text">
          {{
            statusAction === 'close'
              ? 'このプロジェクトを終了しますか？'
              : 'このプロジェクトを再開しますか？'
          }}
        </p>
        <p v-if="statusAction === 'close'" class="confirm-note">
          終了後はメンバー追加・工数登録ができなくなります。「再開」で元に戻せます。
        </p>
        <div class="confirm-actions">
          <BaseButton variant="secondary" :disabled="changingStatus" @click="cancelStatusChange">
            キャンセル
          </BaseButton>
          <BaseButton
            :variant="statusAction === 'close' ? 'danger' : 'primary'"
            :loading="changingStatus"
            loading-text="処理中..."
            @click="confirmStatusChange"
          >
            {{ statusAction === 'close' ? '終了' : '再開' }}
          </BaseButton>
        </div>
      </div>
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
  padding: 18px var(--space-6) 0;
  flex-shrink: 0;
}

.modal-title-group {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex: 1;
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
  flex: 1;
  min-width: 0;
}

/* Hàng tên dự án: badge trạng thái đặt ngay sau tên. */
.title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

.status-badge {
  flex-shrink: 0;
}

/* Góc trên bên phải: 編集 — cao bằng icon thư mục (36px) để căn giữa theo hàng tên dự án. */
.header-actions {
  display: flex;
  align-items: center;
  min-height: 36px;
  flex-shrink: 0;
}

/* Xám trung tính: tách biệt với `＋ メンバー追加` (viền xanh). */
.edit-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 10px;
  border: 1px solid var(--color-ams-border);
  border-radius: 6px;
  background-color: #ffffff;
  color: var(--color-deep-ocean);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease;
}

.edit-btn:hover:not(:disabled) {
  border-color: #b7c7d8;
  background-color: var(--color-ams-surface);
}

.edit-btn:disabled {
  cursor: not-allowed;
  opacity: 0.5;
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

/* Body: được co lại trong modal (min-height: 0) để danh sách thành viên tự cuộn. */
.modal-body {
  padding: var(--space-4) var(--space-6) var(--space-5);
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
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

.add-member-btn:hover:not(:disabled) {
  background-color: #e3eef8;
}

.add-member-btn:disabled {
  border-color: var(--color-disabled);
  background-color: var(--color-ams-surface);
  color: var(--color-disabled);
  cursor: not-allowed;
}

/*
 * Nhiều thành viên -> danh sách tự cuộn bên trong (tiêu đề `メンバーリスト` và nút thêm vẫn đứng yên).
 * min-height: 0 cho phép co lại trong flex cột; overflow-y: auto hiện thanh cuộn thay vì cắt mất dòng.
 */
.member-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border: 1px solid var(--color-ams-border);
  border-radius: 8px;
  overflow-y: auto;
  min-height: 0;
  overscroll-behavior: contain;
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
  flex-shrink: 0;
}

/* Màu nền avatar theo userId (xem avatarTone). */
.tone-blue {
  background-color: #dbeafe;
  color: #1e40af;
}

.tone-green {
  background-color: #d1fae5;
  color: #047857;
}

.tone-amber {
  background-color: #fef3c7;
  color: #b45309;
}

.tone-pink {
  background-color: #fce7f3;
  color: #be185d;
}

.tone-violet {
  background-color: #ede9fe;
  color: #6d28d9;
}

.tone-slate {
  background-color: #e2e8f0;
  color: #334155;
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

.member-name-text {
  cursor: default;
  border-radius: 2px;
}

.member-name-text:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

/* Tooltip họ tên: fixed để không bị .member-list (overflow-y: auto) cắt. */
.name-tooltip {
  position: fixed;
  z-index: 200;
  max-width: 280px;
  padding: 4px 8px;
  border-radius: 4px;
  background-color: var(--color-deep-ocean);
  color: #ffffff;
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  pointer-events: none;
  box-shadow: 0 2px 8px rgba(18, 40, 75, 0.25);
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

.remove-member-btn {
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
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.remove-member-btn:hover,
.remove-member-btn:focus-visible {
  background-color: var(--color-danger-bg);
  color: var(--color-danger);
}

/* Hộp xác nhận gỡ thành viên */
.confirm-overlay {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background-color: var(--color-modal-overlay);
}

.confirm-card {
  width: 100%;
  max-width: 360px;
  padding: 20px;
  background-color: #ffffff;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  color: var(--color-ams-text);
}

.confirm-title {
  margin: 0 0 10px;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.confirm-text {
  margin: 0 0 6px;
  font-size: 14px;
  word-break: break-word;
}

.confirm-note {
  margin: 0 0 18px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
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

/* Footer: thao tác dự án bên trái, `閉じる` luôn bên phải. */
.modal-footer {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: 14px var(--space-6);
  border-top: 1px solid var(--color-border);
  background-color: var(--color-bg);
  flex-shrink: 0;
}

.modal-footer > :last-child {
  margin-left: auto;
}

.project-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.action-danger,
.action-outline {
  display: inline-flex;
  align-items: center;
  padding: 6px 10px;
  border-radius: 6px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

/* Danger outline: プロジェクトを終了 */
.action-danger {
  border: 1px solid var(--color-danger);
  background-color: #ffffff;
  color: var(--color-danger);
}

.action-danger:hover:not(:disabled) {
  background-color: var(--color-danger-bg);
}

/* Outline: 再開 */
.action-outline {
  border: 1px solid var(--color-brand-primary);
  background-color: #f2f7fc;
  color: var(--color-brand-primary);
}

.action-outline:hover:not(:disabled) {
  background-color: #e3eef8;
}

.action-danger:disabled,
.action-outline:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}
</style>
