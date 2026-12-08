<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';

export interface SelectOptionItem {
  value: number | null;
  label: string;
  subLabel?: string;
}

const props = withDefaults(
  defineProps<{
    modelValue: number | null;
    options: SelectOptionItem[];
    searchable?: boolean;
    searchPlaceholder?: string;
    width?: string;
    disabled?: boolean;
  }>(),
  {
    searchable: false,
    searchPlaceholder: '検索...',
    width: '180px',
    disabled: false,
  },
);

const emit = defineEmits<{
  (e: 'update:modelValue', value: number | null): void;
}>();

const rootRef = ref<HTMLElement | null>(null);
const isOpen = ref(false);
const keyword = ref('');

const selectedOption = computed(() =>
  props.options.find((opt) => opt.value === props.modelValue) ?? props.options[0] ?? null,
);

const filteredOptions = computed(() => {
  const q = keyword.value.trim().toLowerCase();
  if (!props.searchable || !q) {
    return props.options;
  }
  return props.options.filter(
    (opt) =>
      opt.value === null ||
      opt.label.toLowerCase().includes(q) ||
      (opt.subLabel && opt.subLabel.toLowerCase().includes(q)),
  );
});

function toggleDropdown() {
  if (props.disabled) return;
  isOpen.value = !isOpen.value;
  if (!isOpen.value) {
    keyword.value = '';
  }
}

function selectOption(opt: SelectOptionItem) {
  emit('update:modelValue', opt.value);
  isOpen.value = false;
  keyword.value = '';
}

function handleOutsideClick(event: MouseEvent) {
  if (rootRef.value && !rootRef.value.contains(event.target as Node)) {
    isOpen.value = false;
    keyword.value = '';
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
  <div ref="rootRef" class="filter-select" :style="{ width }">
    <button
      type="button"
      class="filter-select__trigger"
      :class="{ 'is-open': isOpen }"
      :disabled="disabled"
      @click="toggleDropdown"
    >
      <span class="filter-select__label">{{ selectedOption?.label ?? '' }}</span>
      <svg
        class="filter-select__chevron"
        :class="{ rotated: isOpen }"
        viewBox="0 0 20 20"
        fill="none"
        stroke="currentColor"
        stroke-width="1.8"
      >
        <path d="M5 7.5L10 12.5L15 7.5" stroke-linecap="round" stroke-linejoin="round" />
      </svg>
    </button>

    <div v-if="isOpen" class="filter-select__menu">
      <div v-if="searchable" class="filter-select__search-wrap">
        <input
          v-model="keyword"
          type="text"
          class="filter-select__search"
          :placeholder="searchPlaceholder"
        />
      </div>

      <ul class="filter-select__list" role="listbox">
        <li
          v-for="opt in filteredOptions"
          :key="String(opt.value)"
          role="option"
          :aria-selected="opt.value === modelValue"
          class="filter-select__item"
          :class="{ 'is-selected': opt.value === modelValue }"
          @click="selectOption(opt)"
        >
          <span class="filter-select__item-text">
            <span>{{ opt.label }}</span>
            <span v-if="opt.subLabel" class="filter-select__sub">{{ opt.subLabel }}</span>
          </span>
          <svg
            v-if="opt.value === modelValue"
            class="filter-select__check"
            viewBox="0 0 20 20"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
          >
            <path d="M4.5 10.5L8.2 14.2L15.5 6.5" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </li>

        <li v-if="filteredOptions.length === 0" class="filter-select__empty">
          該当する項目がありません
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.filter-select {
  position: relative;
}

.filter-select__trigger {
  width: 100%;
  height: var(--control-height);
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: var(--font-size-body);
  font-weight: 500;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.filter-select__trigger:hover:not(:disabled),
.filter-select__trigger.is-open {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(0, 85, 160, 0.12);
}

.filter-select__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.filter-select__chevron {
  width: 16px;
  height: 16px;
  color: var(--color-text-muted);
  flex-shrink: 0;
  transition: transform 0.15s ease;
}

.filter-select__chevron.rotated {
  transform: rotate(180deg);
  color: var(--color-primary);
}

.filter-select__menu {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  z-index: 50;
  min-width: 100%;
  width: max-content;
  max-width: 280px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
}

.filter-select__search-wrap {
  padding: 8px;
  border-bottom: 1px solid var(--color-border);
}

.filter-select__search {
  width: 100%;
  padding: 6px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-sm);
  outline: none;
}

.filter-select__search:focus {
  border-color: var(--color-primary);
}

.filter-select__list {
  list-style: none;
  margin: 0;
  padding: 4px 0;
  max-height: 240px;
  overflow-y: auto;
}

.filter-select__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 12px;
  font-size: var(--font-size-body);
  color: var(--color-text);
  cursor: pointer;
  transition: background-color 0.12s ease;
}

.filter-select__item:hover {
  background: var(--color-bg);
}

.filter-select__item.is-selected {
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-weight: 700;
}

.filter-select__item-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.filter-select__sub {
  font-size: var(--font-size-caption);
  color: var(--color-text-muted);
  font-weight: 400;
}

.filter-select__check {
  width: 16px;
  height: 16px;
  color: var(--color-primary);
  flex-shrink: 0;
}

.filter-select__empty {
  padding: 12px;
  text-align: center;
  font-size: var(--font-size-sm);
  color: var(--color-text-muted);
}
</style>

