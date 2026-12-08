<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import type { EmployeeOption } from '@/types/attendance';

interface Props {
  modelValue: number | null;
  options: EmployeeOption[];
  disabled?: boolean;
  loading?: boolean;
  label?: string;
}

const props = withDefaults(defineProps<Props>(), {
  disabled: false,
  loading: false,
  label: 'アカウント：',
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: number): void;
}>();

const containerRef = ref<HTMLElement | null>(null);
const isOpen = ref<boolean>(false);
const searchText = ref<string>('');
const highlightedIndex = ref<number>(0);

const selectedOption = computed<EmployeeOption | null>(
  () => props.options.find((opt) => opt.userId === props.modelValue) ?? null,
);

function formatOptionLabel(option: EmployeeOption): string {
  return `${option.userName} (${option.fullname})`;
}

function syncDisplayWithSelected(): void {
  searchText.value = selectedOption.value ? formatOptionLabel(selectedOption.value) : '';
}

watch(
  () => [props.modelValue, props.options],
  () => {
    if (!isOpen.value) {
      syncDisplayWithSelected();
    }
  },
  { immediate: true },
);

const filteredOptions = computed<EmployeeOption[]>(() => {
  const keyword = searchText.value.trim().toLowerCase();
  if (!keyword) {
    return props.options;
  }

  // If text matches the currently selected formatted display label, show all options on open
  if (selectedOption.value && searchText.value === formatOptionLabel(selectedOption.value)) {
    return props.options;
  }

  return props.options.filter(
    (option) =>
      option.userName.toLowerCase().includes(keyword) ||
      option.fullname.toLowerCase().includes(keyword),
  );
});

function openDropdown(): void {
  if (props.disabled || props.loading) {
    return;
  }
  isOpen.value = true;
  if (selectedOption.value && searchText.value === formatOptionLabel(selectedOption.value)) {
    searchText.value = '';
  }
  const idx = filteredOptions.value.findIndex((opt) => opt.userId === props.modelValue);
  highlightedIndex.value = idx >= 0 ? idx : 0;
}

function closeDropdown(): void {
  isOpen.value = false;
  syncDisplayWithSelected();
}

function selectOption(option: EmployeeOption): void {
  isOpen.value = false;
  searchText.value = formatOptionLabel(option);
  if (option.userId !== props.modelValue) {
    emit('update:modelValue', option.userId);
  }
}

function handleInput(event: Event): void {
  const target = event.target as HTMLInputElement;
  searchText.value = target.value;
  if (!isOpen.value) {
    isOpen.value = true;
  }
  highlightedIndex.value = 0;
}

function handleKeyDown(event: KeyboardEvent): void {
  if (!isOpen.value) {
    if (event.key === 'ArrowDown' || event.key === 'Enter') {
      event.preventDefault();
      openDropdown();
    }
    return;
  }

  const list = filteredOptions.value;
  if (event.key === 'ArrowDown') {
    event.preventDefault();
    if (list.length > 0) {
      highlightedIndex.value = (highlightedIndex.value + 1) % list.length;
    }
  } else if (event.key === 'ArrowUp') {
    event.preventDefault();
    if (list.length > 0) {
      highlightedIndex.value = (highlightedIndex.value - 1 + list.length) % list.length;
    }
  } else if (event.key === 'Enter') {
    event.preventDefault();
    const picked = list[highlightedIndex.value];
    if (picked) {
      selectOption(picked);
    }
  } else if (event.key === 'Escape') {
    event.preventDefault();
    closeDropdown();
  }
}

function handleClickOutside(event: MouseEvent): void {
  const target = event.target as Node | null;
  if (containerRef.value && target && !containerRef.value.contains(target)) {
    if (isOpen.value) {
      closeDropdown();
    }
  }
}

onMounted(() => {
  document.addEventListener('mousedown', handleClickOutside);
});

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', handleClickOutside);
});
</script>

<template>
  <div ref="containerRef" class="account-search">
    <label for="account-search-input" class="account-search__label">{{ label }}</label>
    <div class="account-search__control">
      <span class="account-search__icon" aria-hidden="true">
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
          <circle cx="11" cy="11" r="8" />
          <line x1="21" y1="21" x2="16.65" y2="16.65" />
        </svg>
      </span>
      <input
        id="account-search-input"
        type="text"
        class="form-input account-search__input"
        :value="searchText"
        :disabled="disabled || loading"
        :placeholder="loading ? '読み込み中...' : '社員名またはアカウントで検索'"
        role="combobox"
        aria-autocomplete="list"
        :aria-expanded="isOpen"
        aria-controls="account-search-listbox"
        autocomplete="off"
        @focus="openDropdown"
        @click="openDropdown"
        @input="handleInput"
        @keydown="handleKeyDown"
      />
      <button
        type="button"
        class="account-search__toggle"
        :disabled="disabled || loading"
        aria-label="社員候補を開閉"
        title="社員候補を開閉"
        @click="isOpen ? closeDropdown() : openDropdown()"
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
          <polyline points="6 9 12 15 18 9" />
        </svg>
      </button>

      <ul
        v-if="isOpen"
        id="account-search-listbox"
        role="listbox"
        class="account-search__dropdown"
      >
        <li v-if="filteredOptions.length === 0" class="account-search__empty">
          該当する社員がいません
        </li>
        <li
          v-for="(option, index) in filteredOptions"
          :key="option.userId"
          role="option"
          :aria-selected="option.userId === modelValue"
          :class="[
            'account-search__option',
            {
              'is-selected': option.userId === modelValue,
              'is-highlighted': index === highlightedIndex,
            },
          ]"
          @mouseenter="highlightedIndex = index"
          @mousedown.prevent="selectOption(option)"
        >
          <span class="account-search__username">{{ option.userName }}</span>
          <span class="account-search__fullname">({{ option.fullname }})</span>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.account-search {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.account-search__label {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
  white-space: nowrap;
}

.account-search__control {
  position: relative;
  width: 300px;
  max-width: 100%;
}

.account-search__icon {
  position: absolute;
  left: 10px;
  top: 50%;
  transform: translateY(-50%);
  display: inline-flex;
  color: var(--color-secondary);
  pointer-events: none;
}

.account-search__input {
  padding-left: 34px;
  padding-right: 34px;
  border-color: var(--color-border);
  border-radius: var(--radius-md);
  color: var(--color-text);
  font-size: var(--font-size-body);
  box-shadow: var(--shadow-sm);
}

.account-search__input:focus {
  border-color: var(--color-primary);
}

.account-search__toggle {
  position: absolute;
  right: 6px;
  top: 50%;
  transform: translateY(-50%);
  width: 24px;
  height: 24px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
}

.account-search__toggle:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.account-search__dropdown {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  z-index: 30;
  margin: 0;
  padding: 6px 0;
  list-style: none;
  max-height: 260px;
  overflow-y: auto;
  background-color: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-lg);
}

.account-search__option {
  display: flex;
  align-items: baseline;
  gap: 6px;
  padding: 8px 12px;
  font-size: var(--font-size-body);
  color: var(--color-text);
  cursor: pointer;
}

.account-search__option.is-highlighted {
  background-color: var(--color-bg);
}

.account-search__option.is-selected {
  background-color: var(--color-primary-soft);
  color: var(--color-primary);
  font-weight: 600;
}

.account-search__username {
  font-weight: 600;
}

.account-search__fullname {
  font-size: 13px;
  color: var(--color-text-muted);
}

.account-search__empty {
  padding: 10px 12px;
  font-size: 13px;
  color: var(--color-text-muted);
  text-align: center;
}
</style>
