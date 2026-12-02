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

interface TaskRow {
  uid: number;
  projectId: number | '';
  taskId: number | '';
  hours: number;
  minutes: number;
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

const projects = ref<ProjectSummary[]>([]);
const tasks = ref<TaskOption[]>([]);

let nextRowUid = 1;

const form = reactive({
  checkInHour: '08',
  checkInMinute: '00',
  checkOutHour: '17',
  checkOutMinute: '00',
  breakMinutes: 60,
  rows: [] as TaskRow[],
});

const workDate = computed(() => String(route.params.workDate || ''));
const userDisplayName = computed(() => authStore.user?.fullname || authStore.user?.userName || '');
const formattedHeaderTitle = computed(() => {
  const datePart = formatDateJpLong(workDate.value);
  return userDisplayName.value ? `${datePart} ${userDisplayName.value}` : datePart;
});

function createEmptyRow(): TaskRow {
  return {
    uid: nextRowUid++,
    projectId: projects.value[0]?.projectId ?? '',
    taskId: tasks.value[0]?.taskId ?? '',
    hours: 0,
    minutes: 0,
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
      form.rows = detailRes.details.map((d) => ({
        uid: nextRowUid++,
        projectId: d.projectId,
        taskId: d.taskId,
        hours: Math.floor(d.effortMinutes / 60),
        minutes: d.effortMinutes % 60,
      }));
    } else {
      form.rows = [createEmptyRow()];
    }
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

function addRow() {
  if (!canAddRow.value) return;
  form.rows.push(createEmptyRow());
}

function removeRow(uid: number) {
  if (isLocked.value || form.rows.length <= 1) return;
  form.rows = form.rows.filter((r) => r.uid !== uid);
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
  if (form.breakMinutes < 0 || form.breakMinutes % 10 !== 0) {
    return '休憩時間は0以上かつ10分単位で入力してください。';
  }
  if (shift.value.actualMinutes <= 0) {
    return '実労働時間は0より大きくなるように入力してください。';
  }
  if (form.rows.length < 1 || form.rows.length > 20) {
    return '作業詳細は1件以上20件以下で入力してください。';
  }
  for (let i = 0; i < form.rows.length; i++) {
    const row = form.rows[i];
    const effort = row.hours * 60 + row.minutes;
    if (!row.projectId || !row.taskId) {
      return `${i + 1}行目のプロジェクトと作業を選択してください。`;
    }
    if (effort <= 0 || effort > 1850 || effort % 10 !== 0) {
      return `${i + 1}行目の作業時間は0:10〜30:50（10分単位）で入力してください。`;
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
          formError.value = '他の社員の勤怠データは修正できません。';
          break;
        case 'RESOURCE_NOT_FOUND':
          formError.value = '対象の勤怠データが見つかりません。';
          break;
        case 'UNAUTHORIZED':
          formError.value = 'ログインの有効期限が切れました。再度ログインしてください。';
          break;
        default:
          formError.value = '更新に失敗しました。時間をおいて再度お試しください。';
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
      <button type="button" class="back-btn" aria-label="勤怠一覧に戻る" @click="goBackToList">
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
      <div v-if="formError" class="alert-error">{{ formError }}</div>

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
            <label class="sub-label">休憩時間</label>
            <div class="break-input-group">
              <input
                v-model.number="form.breakMinutes"
                type="number"
                min="0"
                step="10"
                class="break-input"
                :disabled="isLocked || submitting || shift.autoZeroBreak"
              />
              <span class="unit-text">分</span>
            </div>
            <span v-if="shift.autoZeroBreak" class="hint-text">昼休憩外のため自動0分</span>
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
        <h2 class="section-title">作業詳細</h2>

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
                    :disabled="isLocked || submitting"
                  >
                    <option value="" disabled>選択してください</option>
                    <option v-for="proj in projects" :key="proj.projectId" :value="proj.projectId">
                      {{ proj.projectName }}
                    </option>
                  </select>
                </td>
                <td>
                  <select
                    v-model="row.taskId"
                    class="select-input full-width"
                    :disabled="isLocked || submitting"
                  >
                    <option value="" disabled>選択してください</option>
                    <option v-for="t in tasks" :key="t.taskId" :value="t.taskId">
                      {{ t.taskName }}
                    </option>
                  </select>
                </td>
                <td>
                  <select
                    v-model.number="row.hours"
                    class="select-input"
                    :disabled="isLocked || submitting"
                  >
                    <option v-for="h in TASK_HOUR_OPTIONS" :key="h" :value="h">{{ h }}</option>
                  </select>
                </td>
                <td>
                  <select
                    v-model.number="row.minutes"
                    class="select-input"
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

      <div class="page-actions">
        <button type="button" class="btn-cancel" :disabled="submitting" @click="goBackToList">
          キャンセル
        </button>
        <button
          type="button"
          class="btn-submit"
          :disabled="isLocked || submitting"
          @click="handleSubmit"
        >
          {{ submitting ? '更新中...' : '登録' }}
        </button>
      </div>
    </template>
  </section>
</template>

<style scoped>
.scr03-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.top-nav-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.back-btn {
  width: 36px;
  height: 36px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-deep-ocean);
  font-size: 1.15rem;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.back-btn:hover {
  background: #f1f5f9;
}

.page-heading {
  display: flex;
  align-items: center;
  gap: 10px;
}

.heading-icon {
  width: 24px;
  height: 24px;
  color: var(--color-brand-primary);
}

.page-heading h1 {
  margin: 0;
  font-size: 1.3rem;
  font-weight: 800;
  color: var(--color-deep-ocean);
}

.status-card {
  text-align: center;
  padding: 32px 20px;
}

.error-text {
  color: var(--color-danger);
  margin: 0 0 16px;
}

.alert-warning {
  padding: 12px 16px;
  border-radius: var(--radius-sm);
  background: var(--color-accent-bg);
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: 0.9rem;
  font-weight: 600;
}

.alert-error {
  padding: 12px 16px;
  border-radius: var(--radius-sm);
  background: var(--color-danger-bg);
  color: var(--color-danger);
  font-size: 0.9rem;
  font-weight: 500;
}

.section-card {
  padding: 22px 24px;
}

.section-title {
  margin: 0 0 16px;
  font-size: 1rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.time-inputs-row {
  display: flex;
  flex-wrap: wrap;
  gap: 28px;
  align-items: flex-start;
  padding-bottom: 18px;
  border-bottom: 1px solid #f1f5f9;
}

.time-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.sub-label {
  font-size: 0.8rem;
  color: var(--color-text-muted);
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
  gap: 8px;
}

.colon {
  font-weight: 700;
  color: var(--color-text-muted);
}

.select-input {
  padding: 8px 12px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  font-size: 0.92rem;
  color: var(--color-text);
}

.select-input.full-width {
  width: 100%;
}

.break-input-group {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.break-input {
  width: 84px;
  padding: 8px 10px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  font-size: 0.92rem;
  text-align: center;
}

.unit-text {
  font-size: 0.9rem;
  color: var(--color-text-muted);
}

.hint-text {
  font-size: 0.74rem;
  color: var(--color-secondary);
}

.summary-metrics {
  display: flex;
  align-items: center;
  gap: 36px;
  padding-top: 16px;
}

.metric-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.metric-label {
  font-size: 0.78rem;
  color: var(--color-text-muted);
}

.metric-value {
  font-size: 1.75rem;
  font-weight: 800;
  line-height: 1.15;
}

.metric-value.regular {
  color: #10b981;
}

.metric-value.overtime {
  color: #f59e0b;
}

.task-table-wrapper {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  overflow: hidden;
}

.task-table {
  width: 100%;
  border-collapse: collapse;
}

.task-table th {
  background: #eaf3fb;
  color: var(--color-deep-ocean);
  font-size: 0.82rem;
  font-weight: 700;
  text-align: left;
  padding: 11px 12px;
  border-bottom: 1px solid var(--color-border);
}

.task-table td {
  padding: 10px 12px;
  border-bottom: 1px solid #f1f5f9;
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
}

.cell-action {
  text-align: center;
}

.remove-row-btn {
  width: 30px;
  height: 30px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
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
  background: #fafcfe;
}

.add-row-btn {
  padding: 7px 14px;
  border: 1px solid var(--color-secondary);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-brand-primary);
  font-size: 0.85rem;
  font-weight: 600;
  cursor: pointer;
}

.add-row-btn:hover:not(:disabled) {
  background: #eff6ff;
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
  background: #eaf3fb;
  color: var(--color-deep-ocean);
  font-size: 0.875rem;
}

.gokei-badge.mismatch {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.page-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 4px;
}

.btn-cancel {
  padding: 10px 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font-weight: 600;
  cursor: pointer;
}

.btn-cancel:hover:not(:disabled) {
  background: #f1f5f9;
}

.btn-submit {
  padding: 10px 28px;
  border: none;
  border-radius: var(--radius-sm);
  background: var(--color-brand-primary);
  color: #ffffff;
  font-weight: 600;
  cursor: pointer;
}

.btn-submit:hover:not(:disabled) {
  background: var(--color-brand-primary-hover);
}

.btn-submit:disabled,
.btn-cancel:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
