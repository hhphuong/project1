<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { attendanceApi } from '@/api/attendanceApi';
import type { DailyLogItem, HolidayType } from '@/types/attendance';
import {
  formatDateSlashJp,
  getTodayDateString,
  isDateLocked,
  isFutureDate,
  toLocalDateString,
} from '@/utils/attendanceTime';

const props = defineProps<{
  modelValue: string;
  disabled?: boolean;
}>();

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void;
}>();

interface CalendarCell {
  isoDate: string;
  day: number;
  inCurrentMonth: boolean;
  isSelected: boolean;
  isSaturday: boolean;
  isSunday: boolean;
  holidayName: string | null;
  holidayType: HolidayType | null;
  isRegistered: boolean;
  isDisabled: boolean;
  disabledReason: string;
}

const rootRef = ref<HTMLElement | null>(null);
const isOpen = ref(false);
const loadingMonth = ref(false);
const hoveredCell = ref<CalendarCell | null>(null);

const initialDate = props.modelValue ? new Date(`${props.modelValue}T00:00:00`) : new Date();
const viewYear = ref(initialDate.getFullYear());
const viewMonth = ref(initialDate.getMonth() + 1); // 1..12

const monthDataMap = ref<Record<string, DailyLogItem>>({});
const loadedMonths = ref<Set<string>>(new Set());

const weekdays = ['日', '月', '火', '水', '木', '金', '土'];

const displayText = computed(() =>
  props.modelValue ? formatDateSlashJp(props.modelValue) : '日付を選択してください',
);

const currentYearMonthKey = computed(
  () => `${viewYear.value}-${String(viewMonth.value).padStart(2, '0')}`,
);

async function loadMonthMeta(yearMonth: string) {
  if (loadedMonths.value.has(yearMonth)) return;
  loadingMonth.value = true;
  try {
    const res = await attendanceApi.getMonthlyDailyLogs({
      month: yearMonth,
      recordedOnly: false,
      page: 1,
      size: 31,
    });
    const nextMap = { ...monthDataMap.value };
    for (const item of res.days) {
      nextMap[item.workDate] = item;
    }
    monthDataMap.value = nextMap;
    loadedMonths.value.add(yearMonth);
  } catch {
    // Keep calendar usable even if metadata fetch fails; backend still validates on submit.
  } finally {
    loadingMonth.value = false;
  }
}

watch([isOpen, currentYearMonthKey], ([open, ym]) => {
  if (open) {
    loadMonthMeta(ym);
  }
});

const cells = computed<CalendarCell[]>(() => {
  const year = viewYear.value;
  const month = viewMonth.value;
  const firstDay = new Date(year, month - 1, 1);
  const startWeekday = firstDay.getDay(); // 0=Sun
  const daysInMonth = new Date(year, month, 0).getDate();
  const prevMonthDays = new Date(year, month - 1, 0).getDate();

  const list: CalendarCell[] = [];

  for (let i = startWeekday - 1; i >= 0; i--) {
    const d = prevMonthDays - i;
    const dt = new Date(year, month - 2, d);
    list.push(buildCell(toLocalDateString(dt), d, false));
  }

  for (let d = 1; d <= daysInMonth; d++) {
    const dt = new Date(year, month - 1, d);
    list.push(buildCell(toLocalDateString(dt), d, true));
  }

  const remainder = list.length % 7;
  if (remainder > 0) {
    const trailing = 7 - remainder;
    for (let d = 1; d <= trailing; d++) {
      const dt = new Date(year, month, d);
      list.push(buildCell(toLocalDateString(dt), d, false));
    }
  }

  return list;
});

function buildCell(isoDate: string, day: number, inCurrentMonth: boolean): CalendarCell {
  const meta = monthDataMap.value[isoDate];
  const dt = new Date(`${isoDate}T00:00:00`);
  const dow = dt.getDay();
  const isSunday = dow === 0;
  const isSaturday = dow === 6;
  const isHoliday = meta?.dayType === 'HOLIDAY';
  const holidayType: HolidayType | null = isHoliday ? (meta?.holidayType ?? 'NATIONAL') : null;
  const isRegistered = meta != null && meta.dailyId != null;
  const future = isFutureDate(isoDate);
  const locked = isDateLocked(isoDate);

  let disabledReason = '';
  if (future) {
    disabledReason = '未来の日付は登録できません';
  } else if (locked) {
    disabledReason = '締め切り済みの月は登録できません';
  } else if (isRegistered) {
    disabledReason = '登録済み（勤怠一覧の「修正」から編集）';
  }

  return {
    isoDate,
    day,
    inCurrentMonth,
    isSelected: isoDate === props.modelValue,
    isSaturday,
    isSunday,
    holidayName: meta?.holidayName ?? null,
    holidayType,
    isRegistered,
    isDisabled: !inCurrentMonth || future || locked || isRegistered,
    disabledReason,
  };
}

const activeHolidayInfo = computed(() => {
  const target =
    hoveredCell.value && hoveredCell.value.inCurrentMonth && hoveredCell.value.holidayName
      ? hoveredCell.value
      : cells.value.find((c) => c.isSelected && c.holidayName);
  if (!target || !target.holidayName) return null;

  const badge = target.holidayType === 'COMPANY' ? '会社休日' : '祝日';
  return {
    dateLabel: target.isoDate.replace(/-/g, '/'),
    name: target.holidayName,
    badge,
    type: target.holidayType ?? 'NATIONAL',
  };
});

function getTooltipText(cell: CalendarCell): string {
  return cell.holidayName ?? '';
}

function togglePopup() {
  if (props.disabled) return;
  isOpen.value = !isOpen.value;
}

function prevMonth() {
  hoveredCell.value = null;
  if (viewMonth.value === 1) {
    viewYear.value -= 1;
    viewMonth.value = 12;
  } else {
    viewMonth.value -= 1;
  }
}

function nextMonth() {
  hoveredCell.value = null;
  if (viewMonth.value === 12) {
    viewYear.value += 1;
    viewMonth.value = 1;
  } else {
    viewMonth.value += 1;
  }
}

function selectCell(cell: CalendarCell) {
  if (cell.isDisabled) return;
  emit('update:modelValue', cell.isoDate);
  isOpen.value = false;
}

const isTodayDisabled = computed(() => {
  const todayIso = getTodayDateString();
  const todayYm = todayIso.slice(0, 7);
  // Nếu đang xem tháng khác thì giữ nút 今日 sáng để bấm nhảy nhanh về tháng hiện tại
  if (currentYearMonthKey.value !== todayYm) {
    return false;
  }
  const meta = monthDataMap.value[todayIso];
  const registered = meta != null && meta.dailyId != null;
  return registered || isDateLocked(todayIso);
});

async function selectToday() {
  if (isTodayDisabled.value) return;
  const today = new Date();
  const todayIso = getTodayDateString();
  viewYear.value = today.getFullYear();
  viewMonth.value = today.getMonth() + 1;
  await loadMonthMeta(currentYearMonthKey.value);

  const meta = monthDataMap.value[todayIso];
  const registered = meta != null && meta.dailyId != null;
  if (!registered && !isDateLocked(todayIso)) {
    emit('update:modelValue', todayIso);
    isOpen.value = false;
  }
}

function handleOutsideClick(event: MouseEvent) {
  if (rootRef.value && !rootRef.value.contains(event.target as Node)) {
    isOpen.value = false;
  }
}

onMounted(() => {
  document.addEventListener('mousedown', handleOutsideClick);
});

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', handleOutsideClick);
});
</script>

<template>
  <div ref="rootRef" class="date-picker-wrapper">
    <button
      type="button"
      class="date-input-trigger"
      :class="{ open: isOpen, disabled, 'is-placeholder': !modelValue }"
      :disabled="disabled"
      @click="togglePopup"
    >
      <span class="date-text">{{ displayText }}</span>
      <svg class="calendar-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
        <rect x="3" y="4" width="18" height="18" rx="2" />
        <line x1="16" y1="2" x2="16" y2="6" />
        <line x1="8" y1="2" x2="8" y2="6" />
        <line x1="3" y1="10" x2="21" y2="10" />
      </svg>
    </button>

    <div v-if="isOpen" class="calendar-popover">
      <div class="calendar-header">
        <button type="button" class="nav-btn" aria-label="前月" @click="prevMonth">&lsaquo;</button>
        <span class="month-title">{{ viewYear }}年 {{ viewMonth }}月</span>
        <button type="button" class="nav-btn" aria-label="次月" @click="nextMonth">&rsaquo;</button>
      </div>

      <div class="weekday-row">
        <span
          v-for="(wd, idx) in weekdays"
          :key="wd"
          class="weekday-cell"
          :class="{ sunday: idx === 0, saturday: idx === 6 }"
        >
          {{ wd }}
        </span>
      </div>

      <div class="days-grid" :class="{ loading: loadingMonth }">
        <div
          v-for="cell in cells"
          :key="cell.isoDate"
          class="day-cell-wrapper"
          @mouseenter="hoveredCell = cell"
          @mouseleave="hoveredCell = null"
        >
          <button
            type="button"
            class="day-cell"
            :class="{
              'other-month': !cell.inCurrentMonth,
              selected: cell.isSelected,
              'national-holiday':
                cell.inCurrentMonth && cell.holidayType === 'NATIONAL' && !cell.isSelected,
              'company-holiday':
                cell.inCurrentMonth && cell.holidayType === 'COMPANY' && !cell.isSelected,
              sunday:
                cell.inCurrentMonth && !cell.holidayType && cell.isSunday && !cell.isSelected,
              saturday:
                cell.inCurrentMonth && !cell.holidayType && cell.isSaturday && !cell.isSelected,
              registered: cell.inCurrentMonth && cell.isRegistered,
              disabled: cell.isDisabled,
            }"
            :disabled="cell.isDisabled"
            @click="selectCell(cell)"
          >
            <span>{{ cell.day }}</span>
            <span
              v-if="cell.inCurrentMonth && cell.holidayType"
              class="holiday-dot"
              :class="cell.holidayType === 'COMPANY' ? 'company' : 'national'"
            ></span>
          </button>

          <div
            v-if="cell.inCurrentMonth && getTooltipText(cell)"
            class="day-tooltip"
            role="tooltip"
          >
            {{ getTooltipText(cell) }}
          </div>
        </div>
      </div>

      <div class="calendar-footer">
        <div class="legend-group">
          <span class="legend"><span class="legend-dot national"></span>祝日</span>
          <span class="legend"><span class="legend-dot company"></span>会社休日</span>
        </div>
        <button
          type="button"
          class="today-btn"
          :disabled="isTodayDisabled"
          @click="selectToday"
        >
          今日
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.date-picker-wrapper {
  position: relative;
  width: 240px;
}

.date-input-trigger {
  width: 100%;
  min-height: var(--control-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: var(--font-size-body);
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.date-input-trigger:hover:not(.disabled),
.date-input-trigger.open {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.date-input-trigger.disabled {
  background: var(--color-bg);
  color: var(--color-disabled);
  cursor: not-allowed;
}

.date-input-trigger.is-placeholder {
  color: var(--color-disabled);
  font-weight: 500;
}

.calendar-icon {
  width: 18px;
  height: 18px;
  color: var(--color-secondary);
  flex-shrink: 0;
}

.calendar-popover {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  z-index: 60;
  width: 304px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  padding: 14px;
}

.calendar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.month-title {
  font-size: 0.95rem;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.nav-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  font-size: 1.15rem;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.nav-btn:hover {
  background: #f1f5f9;
  color: var(--color-deep-ocean);
}

.weekday-row {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  text-align: center;
  margin-bottom: 6px;
}

.weekday-cell {
  font-size: 0.75rem;
  font-weight: 600;
  color: var(--color-text-muted);
}

.weekday-cell.saturday {
  color: #0284c7;
}

.weekday-cell.sunday {
  color: #dc2626;
}

.days-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}

.days-grid.loading {
  opacity: 0.6;
}

.day-cell-wrapper {
  position: relative;
  display: flex;
  justify-content: center;
}

.day-cell {
  position: relative;
  width: 34px;
  height: 34px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text);
  font-size: 0.82rem;
  font-weight: 500;
  cursor: pointer;
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.day-cell:hover:not(:disabled) {
  background: #e2e8f0;
}

/* Thứ 7: Chữ xanh dương trên nền thoáng */
.day-cell.saturday {
  background: transparent;
  color: #0284c7;
  font-weight: 600;
}

.day-cell.saturday:hover:not(:disabled) {
  background: #e0f2fe;
}

/* Chủ Nhật: Chữ đỏ trên nền thoáng (cột đầu tiên bên trái) */
.day-cell.sunday {
  background: transparent;
  color: #dc2626;
  font-weight: 600;
}

.day-cell.sunday:hover:not(:disabled) {
  background: #fee2e2;
}

/* Ngày lễ Nhật Bản (祝日 / 赤日): Khoanh tròn nền hồng đỏ + viền đỏ đậm + chấm đỏ */
.day-cell.national-holiday {
  background: #ffe4e6;
  color: #be123c;
  border: 1.5px solid #e11d48;
  font-weight: 700;
}

/* Ngày nghỉ công ty (会社休日): Khoanh tròn nền vàng kem + viền cam + chấm cam */
.day-cell.company-holiday {
  background: #fef3c7;
  color: #b45309;
  border: 1.5px solid #f59e0b;
  font-weight: 700;
}

.day-cell.selected {
  background: var(--color-brand-primary);
  color: #ffffff;
  border-color: var(--color-brand-primary);
  font-weight: 700;
}

.holiday-dot {
  position: absolute;
  bottom: 3px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
}

.holiday-dot.national {
  background: #e11d48;
}

.holiday-dot.company {
  background: #d97706;
}

.day-cell.selected .holiday-dot {
  background: #ffffff;
}

.day-cell.other-month {
  color: #cbd5e1;
}

.day-cell.disabled {
  opacity: 0.48;
  cursor: not-allowed;
}

/* Instant hover tooltip */
.day-tooltip {
  position: absolute;
  bottom: calc(100% + 6px);
  left: 50%;
  transform: translateX(-50%);
  z-index: 80;
  white-space: nowrap;
  padding: 4px 8px;
  border-radius: 6px;
  background: var(--color-deep-ocean);
  color: #ffffff;
  font-size: 0.72rem;
  font-weight: 500;
  box-shadow: var(--shadow-md);
  pointer-events: none;
  opacity: 0;
  visibility: hidden;
  transition: opacity 0.12s ease;
}

.day-cell-wrapper:hover .day-tooltip {
  opacity: 1;
  visibility: visible;
}

.holiday-info-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  font-size: 0.75rem;
}

.holiday-info-bar.national {
  background: #fff1f2;
  color: #be123c;
}

.holiday-info-bar.company {
  background: #fffbeb;
  color: #b45309;
}

.holiday-info-badge {
  font-size: 0.68rem;
  font-weight: 700;
  padding: 1px 5px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.8);
}

.holiday-info-text {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.calendar-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
}

.legend-group {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.legend {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 0.7rem;
  color: var(--color-text-muted);
}

.legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.legend-dot.sat {
  background: #0284c7;
}

.legend-dot.sun {
  background: #dc2626;
}

.legend-dot.national {
  background: #ffe4e6;
  border: 1.5px solid #e11d48;
}

.legend-dot.company {
  background: #fef3c7;
  border: 1.5px solid #f59e0b;
}

.today-btn {
  border: none;
  background: transparent;
  color: var(--color-brand-primary);
  font-size: 0.82rem;
  font-weight: 600;
  cursor: pointer;
  padding: 2px 6px;
  border-radius: 4px;
  flex-shrink: 0;
}

.today-btn:hover:not(:disabled) {
  background: #eff6ff;
}

.today-btn:disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
  opacity: 0.6;
}
</style>
