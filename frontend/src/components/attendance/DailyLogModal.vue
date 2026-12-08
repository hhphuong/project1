<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { attendanceApi } from '@/api/attendanceApi';
import DatePickerPopup from '@/components/attendance/DatePickerPopup.vue';
import { useNotification } from '@/composables/useNotification';
import { ApiClientError } from '@/types/api';
import type { ProjectSummary, TaskOption } from '@/types/attendance';
import {
  calculateShift,
  formatMinutesToHours,
  getTodayDateString,
  HOUR_OPTIONS_24,
  isDateLocked,
  isFutureDate,
  MINUTE_STEP_10_OPTIONS,
  MINUTE_STEP_10_STRINGS,
  TASK_HOUR_OPTIONS,
} from '@/utils/attendanceTime';

interface TaskRow {
  uid: number;
  projectId: number | '';
  taskId: number | '';
  hours: number;
  minutes: number;
}

const props = defineProps<{
  open: boolean;
  initialWorkDate?: string;
}>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'saved', workDate: string): void;
}>();

const router = useRouter();
const { notifySuccess, notifyError } = useNotification();

const loadingMaster = ref(false);
const submitting = ref(false);
const formError = ref('');
const showDiscardConfirm = ref(false);
const initialSnapshot = ref('');

const projects = ref<ProjectSummary[]>([]);
const tasks = ref<TaskOption[]>([]);

let nextRowUid = 1;

const form = reactive({
  workDate: '',
  checkInHour: '08',
  checkInMinute: '00',
  checkOutHour: '17',
  checkOutMinute: '00',
  breakMinutes: 60 as number | string,
  rows: [] as TaskRow[],
});

function serializeFormState(): string {
  return JSON.stringify({
    workDate: form.workDate,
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
  () => initialSnapshot.value !== '' && serializeFormState() !== initialSnapshot.value,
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

function requestClose() {
  if (submitting.value) return;
  if (isDirty.value) {
    showDiscardConfirm.value = true;
    return;
  }
  emit('close');
}

function confirmDiscard() {
  showDiscardConfirm.value = false;
  emit('close');
}

function createEmptyRow(): TaskRow {
  return {
    uid: nextRowUid++,
    projectId: '',
    taskId: '',
    hours: 0,
    minutes: 0,
  };
}

function resetForm(defaultWorkDate: string) {
  formError.value = '';
  showDiscardConfirm.value = false;
  form.workDate = defaultWorkDate;
  form.checkInHour = '08';
  form.checkInMinute = '00';
  form.checkOutHour = '17';
  form.checkOutMinute = '00';
  form.breakMinutes = 60;
  form.rows = [createEmptyRow()];
  initialSnapshot.value = serializeFormState();
}

async function resolveDefaultWorkDate(): Promise<string> {
  if (props.initialWorkDate) {
    return props.initialWorkDate;
  }
  const todayIso = getTodayDateString();
  if (isDateLocked(todayIso)) {
    return '';
  }
  try {
    const monthly = await attendanceApi.getMonthlyDailyLogs({
      month: todayIso.slice(0, 7),
      recordedOnly: false,
      page: 1,
      size: 31,
    });
    const todayItem = monthly.days.find((d) => d.workDate === todayIso);
    if (todayItem && todayItem.dailyId != null) {
      return '';
    }
  } catch {
    // If metadata check fails, fall back safely to empty so user selects explicitly.
    return '';
  }
  return todayIso;
}

async function loadMasterData() {
  loadingMaster.value = true;
  try {
    const [taskRes, projectRes, defaultDate] = await Promise.all([
      attendanceApi.getMasterTasks(),
      attendanceApi.getActiveProjects(100),
      resolveDefaultWorkDate(),
    ]);
    tasks.value = taskRes.tasks;
    projects.value = projectRes.projects;
    resetForm(defaultDate);
  } catch {
    notifyError('マスタデータの取得に失敗しました。時間をおいて再度お試しください。');
    resetForm(props.initialWorkDate || '');
  } finally {
    loadingMaster.value = false;
  }
}

watch(
  () => props.open,
  async (opened) => {
    if (opened) {
      await loadMasterData();
    }
  },
  { immediate: true },
);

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

const canAddRow = computed(() => form.rows.length < 20);
const COMMON_PROJECT_CODE = 'COMMON';

function isCommonProject(projectId: number | ''): boolean {
  if (projectId === '') return false;
  const proj = projects.value.find((p) => p.projectId === projectId);
  return proj?.projectCode?.toUpperCase() === COMMON_PROJECT_CODE;
}

function getAvailableTasksForRow(row: TaskRow): TaskOption[] {
  if (row.projectId === '') return [];
  const common = isCommonProject(row.projectId);
  return tasks.value.filter((t) => Boolean(t.isCommon) === common);
}

function onProjectChange(row: TaskRow) {
  if (row.projectId === '') {
    row.taskId = '';
    return;
  }
  const common = isCommonProject(row.projectId);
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
  if (form.rows.length <= 1) return;
  form.rows = form.rows.filter((r) => r.uid !== uid);
}

function validateBeforeSubmit(): string | null {
  if (!form.workDate) {
    return '対象日を選択してください。';
  }
  if (isFutureDate(form.workDate)) {
    return '未来の日付は登録できません。';
  }
  if (isDateLocked(form.workDate)) {
    return 'この月は締め切り済みのため登録できません。';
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
    const commonProj = isCommonProject(row.projectId);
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
    const res = await attendanceApi.createDailyLog({
      workDate: form.workDate,
      checkInTime: `${form.checkInHour}:${form.checkInMinute}`,
      checkOutTime: `${form.checkOutHour}:${form.checkOutMinute}`,
      breakMinutes: shift.value.effectiveBreakMinutes,
      details: form.rows.map((r) => ({
        projectId: Number(r.projectId),
        taskId: Number(r.taskId),
        effortMinutes: r.hours * 60 + r.minutes,
      })),
    });

    notifySuccess('日別勤怠を登録しました。');
    emit('saved', res.workDate);
    emit('close');
    // Cách 2: Chuyển sang SCR-03 ngay sau khi đăng ký thành công ở POP-01
    await router.push({ name: 'daily-log-edit', params: { workDate: res.workDate } });
  } catch (err) {
    if (err instanceof ApiClientError) {
      switch (err.errorCode) {
        case 'DUPLICATE_WORK_DATE':
          formError.value = 'この日付は既に登録済みです。勤怠一覧の「修正」から編集してください。';
          break;
        case 'MONTH_LOCKED':
          formError.value = 'この月は締め切り済みのため登録できません。';
          break;
        case 'FUTURE_DATE_NOT_ALLOWED':
          formError.value = '未来の日付は登録できません。';
          break;
        case 'EFFORT_MISMATCH':
          formError.value = '作業時間合計が実労働時間と一致しません。';
          break;
        case 'VALIDATION_ERROR':
          formError.value = '入力内容に誤りがあります。各項目を確認してください。';
          break;
        case 'FORBIDDEN_ACCESS':
          notifyError('この操作を行う権限がありません。');
          break;
        case 'UNAUTHORIZED':
          notifyError('ログインの有効期限が切れました。再度ログインしてください。');
          break;
        default:
          notifyError('登録に失敗しました。時間をおいて再度お試しください。');
      }
    } else {
      notifyError('登録に失敗しました。時間をおいて再度お試しください。');
    }
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="modal-backdrop" @click.self="requestClose">
      <div class="modal-dialog" role="dialog" aria-modal="true" aria-labelledby="pop01-title">
        <div class="modal-header">
          <div class="modal-title-group">
            <span class="title-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                <rect x="3" y="4" width="18" height="18" rx="2" />
                <line x1="16" y1="2" x2="16" y2="6" />
                <line x1="8" y1="2" x2="8" y2="6" />
                <line x1="3" y1="10" x2="21" y2="10" />
              </svg>
            </span>
            <h2 id="pop01-title" class="modal-title">日別勤怠登録</h2>
          </div>
          <button type="button" class="close-btn" aria-label="閉じる" @click="requestClose">
            &times;
          </button>
        </div>

        <div class="modal-body">
          <div class="target-date-section">
            <label class="field-label">
              対象日<span class="required-mark">*</span>
            </label>
            <DatePickerPopup v-model="form.workDate" :disabled="submitting" />
          </div>

          <!-- 勤怠情報 -->
          <section class="section-box">
            <h3 class="section-heading">勤怠情報</h3>
            <div class="time-inputs-row">
              <div class="time-field">
                <label class="sub-label">出勤時間<span class="required-mark">*</span></label>
                <div class="time-select-pair">
                  <select v-model="form.checkInHour" class="select-input">
                    <option v-for="h in HOUR_OPTIONS_24" :key="h" :value="h">{{ h }}</option>
                  </select>
                  <span class="colon">:</span>
                  <select v-model="form.checkInMinute" class="select-input">
                    <option v-for="m in MINUTE_STEP_10_STRINGS" :key="m" :value="m">{{ m }}</option>
                  </select>
                </div>
              </div>

              <div class="time-field">
                <label class="sub-label">退勤時間<span class="required-mark">*</span></label>
                <div class="time-select-pair">
                  <select v-model="form.checkOutHour" class="select-input">
                    <option v-for="h in HOUR_OPTIONS_24" :key="h" :value="h">{{ h }}</option>
                  </select>
                  <span class="colon">:</span>
                  <select v-model="form.checkOutMinute" class="select-input">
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
              <div class="metric-divider"></div>
              <div class="metric-item">
                <span class="metric-label">残業時間</span>
                <span class="metric-value overtime">{{ formatMinutesToHours(shift.overtimeMinutes) }}</span>
              </div>
            </div>
          </section>

          <!-- 作業詳細 -->
          <section class="section-box">
            <div class="section-heading-row">
              <h3 class="section-heading">作業詳細</h3>
              <span class="section-note">※ 1件以上・最大20件まで入力してください</span>
            </div>
            <div v-if="loadingMaster" class="loading-text">マスタ読み込み中...</div>
            <div v-else class="task-table-wrapper">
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
                        @change="onProjectChange(row)"
                      >
                        <option value="" disabled>選択してください</option>
                        <option
                          v-for="proj in projects"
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
                        :disabled="row.projectId === ''"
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
                      >
                        <option v-for="h in TASK_HOUR_OPTIONS" :key="h" :value="h">{{ h }}</option>
                      </select>
                    </td>
                    <td>
                      <select
                        v-model.number="row.minutes"
                        class="select-input"
                        :class="{ 'is-placeholder': row.minutes === 0 }"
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
                        :disabled="form.rows.length <= 1"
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
                  :disabled="!canAddRow"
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
          </section>
        </div>

        <div v-if="formError" class="footer-error-bar" role="alert">
          {{ formError }}
        </div>

        <div class="modal-footer">
          <button type="button" class="btn-cancel" :disabled="submitting" @click="requestClose">
            キャンセル
          </button>
          <button
            type="button"
            class="btn-submit"
            :disabled="submitting || loadingMaster"
            @click="handleSubmit"
          >
            {{ submitting ? '登録中...' : '登録' }}
          </button>
        </div>
      </div>

      <!-- 変更破棄確認モーダル -->
      <div
        v-if="showDiscardConfirm"
        class="confirm-backdrop"
        @click.self="showDiscardConfirm = false"
      >
        <div class="confirm-dialog" role="alertdialog" aria-modal="true">
          <h3 class="confirm-title">入力内容の破棄</h3>
          <p class="confirm-message">
            入力した内容が保存されていません。画面を閉じてもよろしいですか？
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
    </div>
  </Teleport>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 50;
  background: var(--color-modal-overlay);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.modal-dialog {
  width: 100%;
  max-width: 780px;
  max-height: 90vh;
  background: var(--color-surface);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 24px;
  border-bottom: 1px solid var(--color-border);
}

.modal-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.title-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: #eff6ff;
  color: var(--color-brand-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.title-icon svg {
  width: 20px;
  height: 20px;
}

.modal-title {
  margin: 0;
  font-size: 1.15rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.close-btn {
  border: none;
  background: transparent;
  font-size: 1.5rem;
  line-height: 1;
  color: var(--color-text-muted);
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 6px;
}

.close-btn:hover {
  background: #f1f5f9;
  color: var(--color-text);
}

.modal-body {
  padding: 20px 24px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.alert-error {
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--color-danger-bg);
  color: var(--color-danger);
  font-size: 0.875rem;
  font-weight: 500;
}

.target-date-section {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 0.875rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.required-mark {
  color: var(--color-danger);
  font-weight: 700;
  margin-left: 3px;
}

.section-box {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  padding: 16px 18px;
  background: var(--color-surface);
}

.section-heading-row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 14px;
}

.section-heading-row .section-heading {
  margin: 0;
}

.section-note {
  font-size: 0.78rem;
  color: var(--color-text-muted);
}

.section-heading {
  margin: 0 0 14px;
  font-size: 0.92rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
  padding-left: 10px;
  border-left: 3px solid var(--color-brand-primary);
}

.time-inputs-row {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  align-items: flex-start;
  padding-bottom: 14px;
  border-bottom: 1px solid #f1f5f9;
}

.time-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.sub-label {
  font-size: 0.78rem;
  color: var(--color-text-muted);
  font-weight: 600;
}

.time-select-pair {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.colon {
  font-weight: 700;
  color: var(--color-text-muted);
}

.select-input {
  appearance: none;
  -webkit-appearance: none;
  padding: 7px 30px 7px 10px;
  border: 1px solid #94a3b8;
  border-radius: var(--radius-sm);
  background-color: var(--color-surface);
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 20 20' fill='none' stroke='%230f172a' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='M5 7.5L10 12.5L15 7.5'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 9px center;
  background-size: 14px 14px;
  font-size: 0.9rem;
  color: var(--color-text);
  cursor: pointer;
}

.select-input:focus {
  outline: none;
  border-color: var(--color-brand-primary);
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
  gap: 8px;
}

.break-input {
  width: 82px;
  padding: 7px 6px 7px 10px;
  border: 1px solid #94a3b8;
  border-radius: var(--radius-sm);
  font-size: 0.9rem;
  text-align: center;
  color: var(--color-text);
}

.break-input::-webkit-inner-spin-button,
.break-input::-webkit-outer-spin-button {
  opacity: 1;
  cursor: pointer;
  filter: contrast(1.8);
}

.unit-text {
  font-size: 0.875rem;
  color: var(--color-text-muted);
}

.hint-text {
  font-size: 0.72rem;
  color: var(--color-secondary);
}

.summary-metrics {
  display: flex;
  align-items: center;
  gap: 28px;
  padding-top: 12px;
}

.metric-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.metric-label {
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.metric-value {
  font-size: 1.5rem;
  font-weight: 800;
  line-height: 1.2;
}

.metric-value.regular {
  color: #10b981;
}

.metric-value.overtime {
  color: #f59e0b;
}

.metric-divider {
  width: 1px;
  height: 36px;
  background: var(--color-border);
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
  font-size: 0.78rem;
  font-weight: 700;
  text-align: left;
  padding: 10px 10px;
  border-bottom: 1px solid var(--color-border);
}

.task-table td {
  padding: 8px 10px;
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
  width: 28px;
  height: 28px;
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
  padding: 10px 12px;
  background: #fafcfe;
}

.add-row-btn {
  padding: 6px 12px;
  border: 1px solid var(--color-secondary);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-brand-primary);
  font-size: 0.82rem;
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
  font-size: 0.85rem;
}

.gokei-badge.mismatch {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding: 14px 24px;
  border-top: 1px solid var(--color-border);
  background: #fafcfe;
}

.btn-cancel {
  padding: 9px 18px;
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
  padding: 9px 22px;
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

.footer-error-bar {
  padding: 10px 24px;
  background: var(--color-danger-bg);
  border-top: 1px solid #fecaca;
  color: var(--color-danger);
  font-size: 0.875rem;
  font-weight: 600;
}

.confirm-backdrop {
  position: fixed;
  inset: 0;
  z-index: 70;
  background: rgba(15, 23, 42, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.confirm-dialog {
  width: 100%;
  max-width: 420px;
  background: var(--color-surface);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-lg);
  padding: 22px 24px;
}

.confirm-title {
  margin: 0 0 10px;
  font-size: 1.05rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.confirm-message {
  margin: 0 0 20px;
  font-size: 0.9rem;
  color: var(--color-ams-text);
  line-height: 1.6;
}

.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.btn-danger {
  padding: 9px 18px;
  border: none;
  border-radius: var(--radius-sm);
  background: var(--color-danger);
  color: #ffffff;
  font-weight: 600;
  cursor: pointer;
}

.btn-danger:hover {
  background: var(--color-danger-hover);
}

.loading-text {
  padding: 16px;
  text-align: center;
  color: var(--color-text-muted);
  font-size: 0.9rem;
}
</style>
