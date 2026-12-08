<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { attendanceApi } from '@/api/attendanceApi';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type { ProjectSummary, TaskOption } from '@/types/attendance';
import {
  calculateShift,
  formatDateJpLong,
  formatMinutesToHours,
  HOUR_OPTIONS_24,
  MINUTE_STEP_10_OPTIONS,
  MINUTE_STEP_10_STRINGS,
  splitTimeString,
  TASK_HOUR_OPTIONS,
} from '@/utils/attendanceTime';

interface LegacyProjectOption {
  projectId: number;
  projectCode: string;
  projectName: string;
}

interface TaskRow {
  uid: number;
  projectId: number | '';
  taskId: number | '';
  hours: number;
  minutes: number;
  legacyProject?: LegacyProjectOption | null;
}

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const { notifySuccess, notifyError } = useNotification();

const loading = ref(true);
const submitting = ref(false);
const pageError = ref('');
const formError = ref('');
const isLocked = ref(false);
const dailyId = ref<number | null>(null);
const recordExists = ref(false);
const showDiscardConfirm = ref(false);
const initialSnapshot = ref('');

const projects = ref<ProjectSummary[]>([]);
const tasks = ref<TaskOption[]>([]);

let nextRowUid = 1;

const form = reactive({
  checkInHour: '08',
  checkInMinute: '00',
  checkOutHour: '17',
  checkOutMinute: '00',
  breakMinutes: 60 as number | string,
  rows: [] as TaskRow[],
});

function serializeFormState(): string {
  return JSON.stringify({
    checkInHour: form.checkInHour,
    checkInMinute: form.checkInMinute,
    checkOutHour: form.checkOutHour,
    checkOutMinute: form.checkOutMinute,
    breakMinutes: form.breakMinutes,
    rows: form.rows.map((r) => ({
      projectId: r.projectId,
      taskId: r.taskId,
      hours: r.hours,
      minutes: r.minutes,
    })),
  });
}

const isDirty = computed(
  () =>
    !isLocked.value &&
    initialSnapshot.value !== '' &&
    serializeFormState() !== initialSnapshot.value,
);

watch(
  form,
  () => {
    if (formError.value) {
      formError.value = '';
    }
  },
  { deep: true },
);

const workDate = computed(() => String(route.params.workDate || ''));
const userDisplayName = computed(() => authStore.user?.fullname || authStore.user?.userName || '');
const formattedHeaderTitle = computed(() => {
  const datePart = formatDateJpLong(workDate.value);
  return userDisplayName.value ? `${datePart} ${userDisplayName.value}` : datePart;
});

function createEmptyRow(): TaskRow {
  return {
    uid: nextRowUid++,
    projectId: '',
    taskId: '',
    hours: 0,
    minutes: 0,
    legacyProject: null,
  };
}

async function loadScreenData() {
  if (!workDate.value) return;
  loading.value = true;
  pageError.value = '';
  formError.value = '';

  try {
    const [detailRes, taskRes, projectRes] = await Promise.all([
      attendanceApi.getDailyLogByWorkDate(workDate.value),
      attendanceApi.getMasterTasks(),
      attendanceApi.getActiveProjects(100),
    ]);

    tasks.value = taskRes.tasks;
    projects.value = projectRes.projects;
    isLocked.value = detailRes.isLocked;
    recordExists.value = detailRes.exists;
    dailyId.value = detailRes.dailyId;

    if (!detailRes.exists || !detailRes.dailyId) {
      pageError.value = '指定された日付の勤怠データが見つかりません。勤怠一覧の「+ 作成」から新規登録してください。';
      return;
    }

    const inTime = splitTimeString(detailRes.checkInTime, '08', '00');
    const outTime = splitTimeString(detailRes.checkOutTime, '17', '00');
    form.checkInHour = inTime.hour;
    form.checkInMinute = inTime.minute;
    form.checkOutHour = outTime.hour;
    form.checkOutMinute = outTime.minute;
    form.breakMinutes = detailRes.breakMinutes ?? 0;

    if (detailRes.details && detailRes.details.length > 0) {
      form.rows = detailRes.details.map((d) => {
        const isInActiveList = projects.value.some((p) => p.projectId === d.projectId);
        return {
          uid: nextRowUid++,
          projectId: d.projectId,
          taskId: d.taskId,
          hours: Math.floor(d.effortMinutes / 60),
          minutes: d.effortMinutes % 60,
          legacyProject: isInActiveList
            ? null
            : {
                projectId: d.projectId,
                projectCode: d.projectCode || '',
                projectName: d.projectName || '',
              },
        };
      });
    } else {
      form.rows = [createEmptyRow()];
    }
    initialSnapshot.value = serializeFormState();
  } catch (err) {
    if (err instanceof ApiClientError && err.errorCode === 'FORBIDDEN_ACCESS') {
      pageError.value = 'この勤怠データを閲覧する権限がありません。';
    } else if (err instanceof ApiClientError && err.errorCode === 'UNAUTHORIZED') {
      pageError.value = 'ログインの有効期限が切れました。再度ログインしてください。';
    } else {
      pageError.value = '勤怠詳細の取得に失敗しました。時間をおいて再度お試しください。';
    }
  } finally {
    loading.value = false;
  }
}

watch(workDate, () => {
  loadScreenData();
}, { immediate: true });

const shift = computed(() =>
  calculateShift(
    form.checkInHour,
    form.checkInMinute,
    form.checkOutHour,
    form.checkOutMinute,
    form.breakMinutes,
  ),
);

const totalTaskMinutes = computed(() =>
  form.rows.reduce((sum, r) => sum + r.hours * 60 + r.minutes, 0),
);

const isEffortMatched = computed(
  () => shift.value.actualMinutes > 0 && totalTaskMinutes.value === shift.value.actualMinutes,
);

const canAddRow = computed(() => !isLocked.value && form.rows.length < 20);
const COMMON_PROJECT_CODE = 'COMMON';

function getAvailableProjectsForRow(row: TaskRow): LegacyProjectOption[] {
  if (
    row.legacyProject &&
    !projects.value.some((p) => p.projectId === row.legacyProject!.projectId)
  ) {
    return [row.legacyProject, ...projects.value];
  }
  return projects.value;
}

function isCommonProject(projectId: number | '', row?: TaskRow): boolean {
  if (projectId === '') return false;
  const proj = projects.value.find((p) => p.projectId === projectId);
  if (proj) {
    return proj.projectCode?.toUpperCase() === COMMON_PROJECT_CODE;
  }
  if (row?.legacyProject && row.legacyProject.projectId === projectId) {
    return row.legacyProject.projectCode?.toUpperCase() === COMMON_PROJECT_CODE;
  }
  return false;
}

function getAvailableTasksForRow(row: TaskRow): TaskOption[] {
  if (row.projectId === '') return [];
  const common = isCommonProject(row.projectId, row);
  const filtered = tasks.value.filter((t) => Boolean(t.isCommon) === common);
  if (row.taskId !== '' && !filtered.some((t) => t.taskId === row.taskId)) {
    const existingTask = tasks.value.find((t) => t.taskId === row.taskId);
    if (existingTask) {
      return [existingTask, ...filtered];
    }
  }
  return filtered;
}

function onProjectChange(row: TaskRow) {
  if (row.projectId === '') {
    row.taskId = '';
    return;
  }
  const common = isCommonProject(row.projectId, row);
  const selectedTask = tasks.value.find((t) => t.taskId === row.taskId);
  if (!selectedTask || Boolean(selectedTask.isCommon) !== common) {
    row.taskId = '';
  }
}

function addRow() {
  if (!canAddRow.value) return;
  form.rows.push(createEmptyRow());
}

function removeRow(uid: number) {
  if (isLocked.value || form.rows.length <= 1) return;
  form.rows = form.rows.filter((r) => r.uid !== uid);
}

function requestGoBack() {
  if (submitting.value) return;
  if (isDirty.value) {
    showDiscardConfirm.value = true;
    return;
  }
  router.push('/daily-logs');
}

function confirmDiscard() {
  showDiscardConfirm.value = false;
  router.push('/daily-logs');
}

function goBackToList() {
  router.push('/daily-logs');
}

function validateBeforeSubmit(): string | null {
  if (isLocked.value) {
    return 'この月は締め切り済みのため修正できません。';
  }
  if (!dailyId.value) {
    return '更新対象の勤怠データがありません。';
  }
  if (form.breakMinutes === '' || form.breakMinutes === null || Number.isNaN(Number(form.breakMinutes))) {
    return '休憩時間を入力してください。';
  }
  const breakVal = Number(form.breakMinutes);
  if (breakVal < 0 || breakVal % 10 !== 0) {
    return '休憩時間は0以上かつ10分単位で入力してください。';
  }
  if (breakVal >= shift.value.shiftMinutes) {
    return '休憩時間は勤務時間より短く入力してください。';
  }
  if (shift.value.actualMinutes <= 0) {
    return '実労働時間は0より大きくなるように入力してください。';
  }
  if (form.rows.length < 1 || form.rows.length > 20) {
    return '作業詳細は1件以上20件以下で入力してください。';
  }
  const hasAnyFilledRow = form.rows.some(
    (r) => r.projectId !== '' || r.taskId !== '' || r.hours > 0 || r.minutes > 0,
  );
  if (!hasAnyFilledRow) {
    return '作業詳細を1件以上入力してください。';
  }
  for (let i = 0; i < form.rows.length; i++) {
    const row = form.rows[i];
    const effort = row.hours * 60 + row.minutes;
    if (!row.projectId || !row.taskId) {
      return `${i + 1}行目のプロジェクトと作業を選択してください。`;
    }
    const selectedTask = tasks.value.find((t) => t.taskId === row.taskId);
    const commonProj = isCommonProject(row.projectId, row);
    if (selectedTask && Boolean(selectedTask.isCommon) !== commonProj) {
      return commonProj
        ? `${i + 1}行目の共通プロジェクトには共通作業を選択してください。`
        : `${i + 1}行目の通常プロジェクトには部門作業を選択してください。`;
    }
    if (effort <= 0 || effort > 1440 || effort % 10 !== 0) {
      return `${i + 1}行目の作業時間は0:10〜24:00（10分単位）で入力してください。`;
    }
  }
  if (totalTaskMinutes.value !== shift.value.actualMinutes) {
    return `作業時間合計（${formatMinutesToHours(totalTaskMinutes.value)}）が実労働時間（${formatMinutesToHours(shift.value.actualMinutes)}）と一致しません。`;
  }
  return null;
}

async function handleSubmit() {
  formError.value = '';
  const validationError = validateBeforeSubmit();
  if (validationError) {
    formError.value = validationError;
    return;
  }

  submitting.value = true;
  try {
    await attendanceApi.updateDailyLog(dailyId.value!, {
      checkInTime: `${form.checkInHour}:${form.checkInMinute}`,
      checkOutTime: `${form.checkOutHour}:${form.checkOutMinute}`,
      breakMinutes: shift.value.effectiveBreakMinutes,
      details: form.rows.map((r) => ({
        projectId: Number(r.projectId),
        taskId: Number(r.taskId),
        effortMinutes: r.hours * 60 + r.minutes,
      })),
    });

    notifySuccess('日別勤怠を更新しました。');
    await router.push('/daily-logs');
  } catch (err) {
    if (err instanceof ApiClientError) {
      switch (err.errorCode) {
        case 'MONTH_LOCKED':
          formError.value = 'この月は締め切り済みのため修正できません。';
          break;
        case 'FUTURE_DATE_NOT_ALLOWED':
          formError.value = '未来の日付は修正できません。';
          break;
        case 'EFFORT_MISMATCH':
          formError.value = '作業時間合計が実労働時間と一致しません。';
          break;
        case 'VALIDATION_ERROR':
          formError.value = '入力内容に誤りがあります。各項目を確認してください。';
          break;
        case 'FORBIDDEN_ACCESS':
          notifyError('他の社員の勤怠データは修正できません。');
          break;
        case 'RESOURCE_NOT_FOUND':
          notifyError('対象の勤怠データが見つかりません。');
          break;
        case 'UNAUTHORIZED':
          notifyError('ログインの有効期限が切れました。再度ログインしてください。');
          break;
        default:
          notifyError('更新に失敗しました。時間をおいて再度お試しください。');
      }
    } else {
      notifyError('更新に失敗しました。時間をおいて再度お試しください。');
    }
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <section class="scr03-page">
    <div class="top-nav-row">
      <button type="button" class="back-btn" aria-label="勤怠一覧に戻る" @click="requestGoBack">
        &larr;
      </button>
      <div class="page-heading">
        <svg class="heading-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
          <rect x="3" y="4" width="18" height="18" rx="2" />
          <line x1="16" y1="2" x2="16" y2="6" />
          <line x1="8" y1="2" x2="8" y2="6" />
          <line x1="3" y1="10" x2="21" y2="10" />
        </svg>
        <h1>{{ formattedHeaderTitle }}</h1>
      </div>
    </div>

    <div v-if="loading" class="card status-card">読み込み中...</div>

    <div v-else-if="pageError" class="card status-card">
      <p class="error-text">{{ pageError }}</p>
      <button type="button" class="btn-cancel" @click="goBackToList">勤怠一覧に戻る</button>
    </div>

    <template v-else-if="recordExists">
      <div v-if="isLocked" class="alert-warning">
        この月は締め切り済みのため閲覧のみ可能です（修正できません）。
      </div>

      <!-- 勤怠情報 -->
      <div class="card section-card">
        <h2 class="section-title">勤怠情報</h2>

        <div class="time-inputs-row">
          <div class="time-field">
            <label class="sub-label">出勤時間<span class="required-mark">*</span></label>
            <div class="time-select-pair">
              <select v-model="form.checkInHour" class="select-input" :disabled="isLocked || submitting">
                <option v-for="h in HOUR_OPTIONS_24" :key="h" :value="h">{{ h }}</option>
              </select>
              <span class="colon">:</span>
              <select v-model="form.checkInMinute" class="select-input" :disabled="isLocked || submitting">
                <option v-for="m in MINUTE_STEP_10_STRINGS" :key="m" :value="m">{{ m }}</option>
              </select>
            </div>
          </div>

          <div class="time-field">
            <label class="sub-label">退勤時間<span class="required-mark">*</span></label>
            <div class="time-select-pair">
              <select v-model="form.checkOutHour" class="select-input" :disabled="isLocked || submitting">
                <option v-for="h in HOUR_OPTIONS_24" :key="h" :value="h">{{ h }}</option>
              </select>
              <span class="colon">:</span>
              <select v-model="form.checkOutMinute" class="select-input" :disabled="isLocked || submitting">
                <option v-for="m in MINUTE_STEP_10_STRINGS" :key="m" :value="m">{{ m }}</option>
              </select>
            </div>
          </div>

          <div class="time-field">
            <label class="sub-label">休憩時間<span class="required-mark">*</span></label>
            <div class="break-input-group">
              <input
                v-model.number="form.breakMinutes"
                type="number"
                min="0"
                max="1430"
                step="10"
                class="break-input"
                :disabled="isLocked || submitting"
              />
              <span class="unit-text">分</span>
            </div>
          </div>
        </div>

        <div class="summary-metrics">
          <div class="metric-item">
            <span class="metric-label">所定内勤務時間</span>
            <span class="metric-value regular">{{ formatMinutesToHours(shift.regularMinutes) }}</span>
          </div>
          <div class="metric-item">
            <span class="metric-label">残業時間</span>
            <span class="metric-value overtime">{{ formatMinutesToHours(shift.overtimeMinutes) }}</span>
          </div>
        </div>
      </div>

      <!-- 作業詳細 (KHÔNG có phân trang) -->
      <div class="card section-card">
        <div class="section-title-row">
          <h2 class="section-title">作業詳細</h2>
          <span class="section-note">※ 1件以上・最大20件まで入力してください</span>
        </div>

        <div class="task-table-wrapper">
          <table class="task-table">
            <thead>
              <tr>
                <th class="col-project">プロジェクト<span class="required-mark">*</span></th>
                <th class="col-task">作業<span class="required-mark">*</span></th>
                <th class="col-hour">時間<span class="required-mark">*</span></th>
                <th class="col-min">分<span class="required-mark">*</span></th>
                <th class="col-total">合計</th>
                <th class="col-action">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in form.rows" :key="row.uid">
                <td>
                  <select
                    v-model="row.projectId"
                    class="select-input full-width"
                    :class="{ 'is-placeholder': row.projectId === '' }"
                    :disabled="isLocked || submitting"
                    @change="onProjectChange(row)"
                  >
                    <option value="" disabled>選択してください</option>
                    <option
                      v-for="proj in getAvailableProjectsForRow(row)"
                      :key="proj.projectId"
                      :value="proj.projectId"
                    >
                      {{ proj.projectName }}
                    </option>
                  </select>
                </td>
                <td>
                  <select
                    v-model="row.taskId"
                    class="select-input full-width"
                    :class="{ 'is-placeholder': row.taskId === '' }"
                    :disabled="isLocked || submitting || row.projectId === ''"
                  >
                    <option value="" disabled>
                      {{ row.projectId === '' ? 'プロジェクトを先に選択' : '選択してください' }}
                    </option>
                    <option v-for="t in getAvailableTasksForRow(row)" :key="t.taskId" :value="t.taskId">
                      {{ t.taskName }}
                    </option>
                  </select>
                </td>
                <td>
                  <select
                    v-model.number="row.hours"
                    class="select-input"
                    :class="{ 'is-placeholder': row.hours === 0 }"
                    :disabled="isLocked || submitting"
                  >
                    <option v-for="h in TASK_HOUR_OPTIONS" :key="h" :value="h">{{ h }}</option>
                  </select>
                </td>
                <td>
                  <select
                    v-model.number="row.minutes"
                    class="select-input"
                    :class="{ 'is-placeholder': row.minutes === 0 }"
                    :disabled="isLocked || submitting"
                  >
                    <option v-for="m in MINUTE_STEP_10_OPTIONS" :key="m" :value="m">{{ m }}</option>
                  </select>
                </td>
                <td class="cell-total">
                  {{ formatMinutesToHours(row.hours * 60 + row.minutes) }}
                </td>
                <td class="cell-action">
                  <button
                    type="button"
                    class="remove-row-btn"
                    :disabled="isLocked || submitting || form.rows.length <= 1"
                    aria-label="行を削除"
                    @click="removeRow(row.uid)"
                  >
                    &times;
                  </button>
                </td>
              </tr>
            </tbody>
          </table>

          <div class="task-table-footer">
            <button
              type="button"
              class="add-row-btn"
              :disabled="!canAddRow || submitting"
              @click="addRow"
            >
              + 行を追加
            </button>
            <div class="gokei-badge" :class="{ mismatch: !isEffortMatched }">
              <span>合計時間</span>
              <strong>{{ formatMinutesToHours(totalTaskMinutes) }}</strong>
            </div>
          </div>
        </div>
      </div>

      <div v-if="formError" class="alert-error" role="alert">{{ formError }}</div>

      <div class="page-actions">
        <button type="button" class="btn-cancel" :disabled="submitting" @click="requestGoBack">
          キャンセル
        </button>
        <button
          type="button"
          class="btn-submit"
          :disabled="isLocked || submitting"
          @click="handleSubmit"
        >
          {{ submitting ? '更新中...' : '更新' }}
        </button>
      </div>
    </template>

    <!-- 変更破棄確認モーダル -->
    <Teleport to="body">
      <div
        v-if="showDiscardConfirm"
        class="confirm-backdrop"
        @click.self="showDiscardConfirm = false"
      >
        <div class="confirm-dialog" role="alertdialog" aria-modal="true">
          <h3 class="confirm-title">入力内容の破棄</h3>
          <p class="confirm-message">
            変更した内容が保存されていません。画面を閉じてもよろしいですか？
          </p>
          <div class="confirm-actions">
            <button type="button" class="btn-cancel" @click="showDiscardConfirm = false">
              入力を続ける
            </button>
            <button type="button" class="btn-danger" @click="confirmDiscard">
              破棄して閉じる
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<style scoped>
.scr03-page {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.top-nav-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.back-btn {
  width: var(--control-height);
  height: var(--control-height);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-deep-ocean);
  font-size: 1.15rem;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.back-btn:hover {
  background: var(--color-bg);
  border-color: var(--color-secondary);
}

.page-heading {
  display: flex;
  align-items: center;
  gap: 10px;
}

.heading-icon {
  width: 24px;
  height: 24px;
  color: var(--color-primary);
}

.page-heading h1 {
  margin: 0;
  font-size: var(--font-size-h1);
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.status-card {
  text-align: center;
  padding: var(--space-8) var(--space-5);
}

.error-text {
  color: var(--color-danger);
  margin: 0 0 var(--space-4);
}

.alert-warning {
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-md);
  background: var(--color-accent-bg);
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: var(--font-size-body);
  font-weight: 600;
}

.alert-error {
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-md);
  background: var(--color-danger-bg);
  color: var(--color-danger);
  font-size: var(--font-size-body);
  font-weight: 500;
}

.section-card {
  padding: var(--space-5);
}

.section-title-row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.section-title-row .section-title {
  margin: 0;
}

.section-note {
  font-size: var(--font-size-caption);
  color: var(--color-text-muted);
}

.section-title {
  margin: 0 0 var(--space-4);
  font-size: var(--font-size-h3);
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.time-inputs-row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: flex-start;
  padding-bottom: var(--space-4);
  border-bottom: 1px solid var(--color-divider);
}

.time-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.sub-label {
  font-size: var(--font-size-sm);
  color: var(--color-deep-ocean);
  font-weight: 600;
}

.required-mark {
  color: var(--color-danger);
  font-weight: 700;
  margin-left: 3px;
}

.time-select-pair {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
}

.colon {
  font-weight: 700;
  color: var(--color-text-muted);
}

.select-input {
  appearance: none;
  -webkit-appearance: none;
  min-height: var(--control-height);
  padding: 7px 30px 7px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background-color: var(--color-surface);
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 20 20' fill='none' stroke='%23334155' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='M5 7.5L10 12.5L15 7.5'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 9px center;
  background-size: 14px 14px;
  font-size: var(--font-size-body);
  color: var(--color-text);
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.select-input:focus {
  outline: none;
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.select-input.full-width {
  width: 100%;
}

.select-input.is-placeholder {
  color: var(--color-disabled);
}

.select-input option {
  color: var(--color-text);
}

.break-input-group {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
}

.break-input {
  width: 88px;
  min-height: var(--control-height);
  padding: 7px 6px 7px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font-size: var(--font-size-body);
  font-variant-numeric: tabular-nums;
  text-align: center;
  color: var(--color-text);
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.break-input:focus {
  outline: none;
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.break-input::-webkit-inner-spin-button,
.break-input::-webkit-outer-spin-button {
  opacity: 1;
  cursor: pointer;
  filter: contrast(1.8);
}

.unit-text {
  font-size: var(--font-size-body);
  color: var(--color-text-muted);
}

.hint-text {
  font-size: var(--font-size-caption);
  color: var(--color-secondary);
}

.summary-metrics {
  display: flex;
  align-items: center;
  gap: var(--space-8);
  padding-top: var(--space-4);
}

.metric-item {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.metric-label {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-muted);
}

.metric-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.metric-value.regular {
  color: var(--color-success);
}

.metric-value.overtime {
  color: var(--color-warning);
}

.task-table-wrapper {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
}

.task-table {
  width: 100%;
  border-collapse: collapse;
}

.task-table th {
  background: var(--color-table-header-soft);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-sm);
  font-weight: 700;
  text-align: left;
  padding: 11px 12px;
  border-bottom: 1px solid var(--color-border);
}

.task-table td {
  padding: 10px 12px;
  border-bottom: 1px solid var(--color-divider);
  vertical-align: middle;
}

.col-project {
  width: 32%;
}

.col-task {
  width: 32%;
}

.col-hour,
.col-min {
  width: 11%;
}

.col-total {
  width: 8%;
  text-align: center !important;
}

.col-action {
  width: 6%;
  text-align: center !important;
}

.cell-total {
  font-weight: 700;
  text-align: center;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.cell-action {
  text-align: center;
}

.remove-row-btn {
  width: 30px;
  height: 30px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-muted);
  font-size: 1rem;
  cursor: pointer;
}

.remove-row-btn:hover:not(:disabled) {
  border-color: var(--color-danger);
  color: var(--color-danger);
}

.remove-row-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.task-table-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  background: var(--color-bg);
}

.add-row-btn {
  min-height: 34px;
  padding: 6px 14px;
  border: 1px solid var(--color-secondary);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-primary);
  font-size: var(--font-size-sm);
  font-weight: 600;
  cursor: pointer;
}

.add-row-btn:hover:not(:disabled) {
  background: var(--color-primary-soft);
}

.add-row-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.gokei-badge {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 6px 14px;
  border-radius: var(--radius-sm);
  background: var(--color-primary-soft);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-body);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.gokei-badge.mismatch {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.page-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-3);
  padding-top: var(--space-1);
}

.btn-cancel {
  min-height: var(--control-height);
  padding: 8px 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-body);
  font-weight: 600;
  cursor: pointer;
}

.btn-cancel:hover:not(:disabled) {
  background: var(--color-bg);
  border-color: var(--color-secondary);
}

.btn-submit {
  min-height: var(--control-height);
  padding: 8px 24px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--color-primary);
  color: #ffffff;
  font-size: var(--font-size-body);
  font-weight: 600;
  cursor: pointer;
}

.btn-submit:hover:not(:disabled) {
  background: var(--color-primary-hover);
}

.btn-submit:disabled,
.btn-cancel:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.confirm-backdrop {
  position: fixed;
  inset: 0;
  z-index: var(--z-confirm);
  background: var(--color-modal-overlay);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-5);
}

.confirm-dialog {
  width: 100%;
  max-width: 420px;
  background: var(--color-surface);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  padding: var(--space-5) var(--space-6);
}

.confirm-title {
  margin: 0 0 10px;
  font-size: var(--font-size-h3);
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.confirm-message {
  margin: 0 0 var(--space-5);
  font-size: var(--font-size-body);
  color: var(--color-text);
  line-height: 1.6;
}

.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
}

.btn-danger {
  min-height: var(--control-height);
  padding: 8px 18px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--color-danger);
  color: #ffffff;
  font-size: var(--font-size-body);
  font-weight: 600;
  cursor: pointer;
}

.btn-danger:hover {
  background: var(--color-danger-hover);
}
</style>
