<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';

interface Props {
  modelValue: string;
  minMonth?: string;
  maxMonth?: string;
  disabled?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
  minMonth: undefined,
  maxMonth: undefined,
  disabled: false,
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void;
}>();

function parseYear(yearMonth?: string): number | null {
  if (!yearMonth) {
    return null;
  }
  const [yearStr] = yearMonth.split('-');
  const parsed = Number(yearStr);
  return Number.isFinite(parsed) && parsed >= 1900 ? parsed : null;
}

function getSystemCurrentYearMonth(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
}

const minYear = computed<number | null>(() => parseYear(props.minMonth));
const maxYear = computed<number | null>(() => parseYear(props.maxMonth));

function clampViewYear(year: number): number {
  let result = year;
  if (minYear.value !== null && result < minYear.value) {
    result = minYear.value;
  }
  if (maxYear.value !== null && result > maxYear.value) {
    result = maxYear.value;
  }
  return result;
}

const containerRef = ref<HTMLElement | null>(null);
const isOpen = ref<boolean>(false);
const viewYear = ref<number>(
  clampViewYear(parseYear(props.modelValue) ?? new Date().getFullYear()),
);
const systemCurrentYearMonth = getSystemCurrentYearMonth();

const MONTHS: readonly number[] = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12];

const displayLabel = computed<string>(() => {
  const parts = props.modelValue.split('-');
  if (parts.length !== 2) {
    return props.modelValue;
  }
  return `${parts[0]}年${parts[1]}月`;
});

const isPrevYearDisabled = computed<boolean>(
  () => minYear.value !== null && viewYear.value <= minYear.value,
);

const isNextYearDisabled = computed<boolean>(
  () => maxYear.value !== null && viewYear.value >= maxYear.value,
);

watch(
  () => [props.modelValue, props.minMonth, props.maxMonth] as const,
  ([nextValue]) => {
    const parsed = parseYear(nextValue) ?? new Date().getFullYear();
    viewYear.value = clampViewYear(parsed);
  },
);

watch(
  () => props.disabled,
  (isDisabled) => {
    if (isDisabled) {
      isOpen.value = false;
    }
  },
);

function formatYearMonth(year: number, month: number): string {
  return `${year}-${String(month).padStart(2, '0')}`;
}

function isMonthDisabled(month: number): boolean {
  const ym = formatYearMonth(viewYear.value, month);
  if (props.minMonth && ym < props.minMonth) {
    return true;
  }
  if (props.maxMonth && ym > props.maxMonth) {
    return true;
  }
  return false;
}

function isSelectedMonth(month: number): boolean {
  return formatYearMonth(viewYear.value, month) === props.modelValue;
}

function isCurrentSystemMonth(month: number): boolean {
  return formatYearMonth(viewYear.value, month) === systemCurrentYearMonth;
}

function togglePopover(): void {
  if (props.disabled) {
    return;
  }
  if (!isOpen.value) {
    viewYear.value = clampViewYear(parseYear(props.modelValue) ?? new Date().getFullYear());
    isOpen.value = true;
  } else {
    isOpen.value = false;
  }
}

function closePopover(): void {
  isOpen.value = false;
}

function shiftViewYear(delta: number): void {
  if (delta < 0 && isPrevYearDisabled.value) {
    return;
  }
  if (delta > 0 && isNextYearDisabled.value) {
    return;
  }
  viewYear.value = clampViewYear(viewYear.value + delta);
}

function selectMonth(month: number): void {
  if (isMonthDisabled(month)) {
    return;
  }
  const nextYearMonth = formatYearMonth(viewYear.value, month);
  isOpen.value = false;
  if (nextYearMonth !== props.modelValue) {
    emit('update:modelValue', nextYearMonth);
  }
}

function handleClickOutside(event: MouseEvent): void {
  const target = event.target as Node | null;
  if (containerRef.value && target && !containerRef.value.contains(target)) {
    closePopover();
  }
}

function handleKeyDown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && isOpen.value) {
    closePopover();
  }
}

onMounted(() => {
  document.addEventListener('mousedown', handleClickOutside);
  document.addEventListener('keydown', handleKeyDown);
});

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', handleClickOutside);
  document.removeEventListener('keydown', handleKeyDown);
});
</script>

<template>
  <div ref="containerRef" class="month-picker">
    <button
      type="button"
      class="month-picker__trigger"
      :disabled="disabled"
      aria-haspopup="dialog"
      :aria-expanded="isOpen"
      aria-label="対象月を選択"
      @click="togglePopover"
    >
      <span class="month-picker__label">{{ displayLabel }}</span>
      <svg
        width="16"
        height="16"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        stroke-linejoin="round"
        :class="['month-picker__chevron', { 'is-open': isOpen }]"
        aria-hidden="true"
      >
        <polyline points="6 9 12 15 18 9" />
      </svg>
    </button>

    <div
      v-if="isOpen"
      class="month-picker__popover"
      role="dialog"
      aria-label="月選択カレンダー"
    >
      <div class="month-picker__header">
        <button
          type="button"
          class="month-picker__year-btn"
          :disabled="isPrevYearDisabled"
          aria-label="前年"
          title="前年"
          @click="shiftViewYear(-1)"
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
            <polyline points="15 18 9 12 15 6" />
          </svg>
        </button>

        <span class="month-picker__year-label">{{ viewYear }}年</span>

        <button
          type="button"
          class="month-picker__year-btn"
          :disabled="isNextYearDisabled"
          aria-label="翌年"
          title="翌年"
          @click="shiftViewYear(1)"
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
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </button>
      </div>

      <div class="month-picker__grid">
        <button
          v-for="month in MONTHS"
          :key="month"
          type="button"
          :disabled="isMonthDisabled(month)"
          :class="[
            'month-picker__cell',
            {
              'is-selected': isSelectedMonth(month),
              'is-current':
                !isSelectedMonth(month) &&
                !isMonthDisabled(month) &&
                isCurrentSystemMonth(month),
            },
          ]"
          @click="selectMonth(month)"
        >
          {{ month }}月
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.month-picker {
  position: relative;
  display: inline-block;
}

.month-picker__trigger {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 144px;
  min-height: var(--control-height);
  padding: 7px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background-color: var(--color-surface);
  color: var(--color-deep-ocean);
  font-size: var(--font-size-body);
  font-weight: 600;
  font-family: inherit;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.month-picker__trigger:hover:not(:disabled) {
  background-color: var(--color-ams-surface);
  border-color: var(--color-secondary);
}

.month-picker__trigger:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.month-picker__chevron {
  color: var(--color-text-muted);
  transition: transform 0.15s ease;
}

.month-picker__chevron.is-open {
  transform: rotate(180deg);
}

.month-picker__popover {
  position: absolute;
  top: calc(100% + 6px);
  right: 0;
  z-index: 40;
  width: 260px;
  padding: 14px;
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
}

.month-picker__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.month-picker__year-btn {
  width: 30px;
  height: 30px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-ams-border);
  border-radius: var(--radius-sm);
  background-color: #ffffff;
  color: var(--color-deep-ocean);
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.month-picker__year-btn:hover:not(:disabled) {
  background-color: var(--color-ams-surface);
  border-color: var(--color-secondary);
}

.month-picker__year-btn:disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
  opacity: 0.55;
}

.month-picker__year-label {
  font-size: 15px;
  font-weight: 700;
  color: var(--color-deep-ocean);
  font-variant-numeric: tabular-nums;
}

.month-picker__grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.month-picker__cell {
  height: 38px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid transparent;
  border-radius: 8px;
  background-color: transparent;
  color: var(--color-ams-text);
  font-size: 14px;
  font-weight: 500;
  font-family: inherit;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease;
}

.month-picker__cell:hover:not(:disabled):not(.is-selected) {
  background-color: #eff6ff;
}

.month-picker__cell:disabled {
  color: var(--color-disabled);
  background-color: transparent;
  border-color: transparent;
  cursor: not-allowed;
}

.month-picker__cell.is-current {
  border-color: var(--color-brand-primary);
  color: var(--color-brand-primary);
  font-weight: 600;
}

.month-picker__cell.is-selected {
  background-color: var(--color-brand-primary);
  border-color: var(--color-brand-primary);
  color: #ffffff;
  font-weight: 700;
}
</style>
