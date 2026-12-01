<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { attendanceApi } from '@/api/attendanceApi';
import type { DailyLogItem } from '@/types/attendance';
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
  isWeekendOrHoliday: boolean;
  holidayName: string | null;
  isRegistered: boolean;
  isDisabled: boolean;
  disabledReason: string;
}

const rootRef = ref<HTMLElement | null>(null);
const isOpen = ref(false);
const loadingMonth = ref(false);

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

  // Leading days from previous month
  for (let i = startWeekday - 1; i >= 0; i--) {
    const d = prevMonthDays - i;
    const dt = new Date(year, month - 2, d);
    const iso = toLocalDateString(dt);
    list.push(buildCell(iso, d, false));
  }

  // Current month days
  for (let d = 1; d <= daysInMonth; d++) {
    const dt = new Date(year, month - 1, d);
    const iso = toLocalDateString(dt);
    list.push(buildCell(iso, d, true));
  }

  // Trailing days to complete 6 rows (42 cells) or 5 rows (35 cells)
  const remainder = list.length % 7;
  if (remainder > 0) {
    const trailing = 7 - remainder;
    for (let d = 1; d <= trailing; d++) {
      const dt = new Date(year, month, d);
      const iso = toLocalDateString(dt);
      list.push(buildCell(iso, d, false));
    }
  }

  return list;
});

function buildCell(isoDate: string, day: number, inCurrentMonth: boolean): CalendarCell {
  const meta = monthDataMap.value[isoDate];
  const dt = new Date(`${isoDate}T00:00:00`);
  const dow = dt.getDay();
  const isWeekend = dow === 0 || dow === 6;
  const isHoliday = meta?.dayType === 'HOLIDAY';
  const isRegistered = meta != null && meta.dailyId != null;
  const future = isFutureDate(isoDate);
  const locked = isDateLocked(isoDate);

  let disabledReason = '';
  if (future) {
    disabledReason = '未来の日付は登録できません';
  } else if (locked) {
    disabledReason = '締め切り済みの月は登録できません';
  } else if (isRegistered) {
    disabledReason = '登録済みです（勤怠一覧の「修正」から編集してください）';
  }

  return {
    isoDate,
    day,
    inCurrentMonth,
    isSelected: isoDate === props.modelValue,
    isWeekendOrHoliday: isWeekend || isHoliday,
    holidayName: meta?.holidayName ?? null,
    isRegistered,
    isDisabled: !inCurrentMonth || future || locked || isRegistered,
    disabledReason,
  };
}

function togglePopup() {
  if (props.disabled) return;
  isOpen.value = !isOpen.value;
}

function prevMonth() {
  if (viewMonth.value === 1) {
    viewYear.value -= 1;
    viewMonth.value = 12;
  } else {
    viewMonth.value -= 1;
  }
}

function nextMonth() {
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

async function selectToday() {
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
      :class="{ open: isOpen, disabled }"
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
          :class="{ weekend: idx === 0 || idx === 6 }"
        >
          {{ wd }}
        </span>
      </div>

      <div class="days-grid" :class="{ loading: loadingMonth }">
        <button
          v-for="cell in cells"
          :key="cell.isoDate"
          type="button"
          class="day-cell"
          :class="{
            'other-month': !cell.inCurrentMonth,
            selected: cell.isSelected,
            'weekend-holiday': cell.inCurrentMonth && cell.isWeekendOrHoliday && !cell.isSelected,
            registered: cell.inCurrentMonth && cell.isRegistered,
            disabled: cell.isDisabled,
          }"
          :disabled="cell.isDisabled"
          :title="cell.disabledReason || cell.holidayName || ''"
          @click="selectCell(cell)"
        >
          {{ cell.day }}
        </button>
      </div>

      <div class="calendar-footer">
        <span class="legend">
          <span class="legend-dot"></span>
          土曜・日曜・祝日
        </span>
        <button type="button" class="today-btn" @click="selectToday">今日</button>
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
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 12px;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 0.925rem;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.date-input-trigger:hover:not(.disabled),
.date-input-trigger.open {
  border-color: var(--color-brand-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.date-input-trigger.disabled {
  background: #f1f5f9;
  color: var(--color-disabled);
  cursor: not-allowed;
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
  width: 280px;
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

.weekday-cell.weekend {
  color: var(--color-secondary);
}

.days-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}

.days-grid.loading {
  opacity: 0.6;
}

.day-cell {
  width: 32px;
  height: 32px;
  margin: 0 auto;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text);
  font-size: 0.82rem;
  font-weight: 500;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.day-cell:hover:not(:disabled) {
  background: #e2e8f0;
}

.day-cell.weekend-holiday {
  background: #e0f2fe;
  color: var(--color-brand-primary);
  font-weight: 600;
}

.day-cell.selected {
  background: var(--color-brand-primary);
  color: #ffffff;
  font-weight: 700;
}

.day-cell.other-month {
  color: #cbd5e1;
}

.day-cell.disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.day-cell.registered {
  text-decoration: line-through;
}

.calendar-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
}

.legend {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #93c5fd;
  display: inline-block;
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
}

.today-btn:hover {
  background: #eff6ff;
}
</style>
