<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue';
import type { SelectableUser } from '@/types/project';

/**
 * POP-03: ô chọn / tìm kiếm nhân viên (searchable dropdown) cho trường `社員`.
 * Lọc phía client theo userName / fullname. Label + dấu `*` bắt buộc do component cha hiển thị
 * (truyền `inputId` để `<label for>` trỏ đúng ô nhập).
 */
interface Props {
  modelValue: number | null;
  options: SelectableUser[];
  inputId: string;
  disabled?: boolean;
  loading?: boolean;
  invalid?: boolean;
  /** id của helper text / error message để gắn aria-describedby. */
  describedBy?: string;
  placeholder?: string;
}

const props = withDefaults(defineProps<Props>(), {
  disabled: false,
  loading: false,
  invalid: false,
  describedBy: undefined,
  placeholder: '社員を選択または検索...',
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: number | null): void;
}>();

const listboxId = `member-select-listbox-${useId()}`;

const containerRef = ref<HTMLElement | null>(null);
const isOpen = ref<boolean>(false);
const searchText = ref<string>('');
const highlightedIndex = ref<number>(0);

const selectedOption = computed<SelectableUser | null>(
  () => props.options.find((opt) => opt.userId === props.modelValue) ?? null,
);

function formatOptionLabel(option: SelectableUser): string {
  return `${option.userName} (${option.fullname})`;
}

function syncDisplayWithSelected(): void {
  searchText.value = selectedOption.value ? formatOptionLabel(selectedOption.value) : '';
}

watch(
  () => [props.modelValue, props.options] as const,
  () => {
    if (!isOpen.value) {
      syncDisplayWithSelected();
    }
  },
  { immediate: true },
);

const filteredOptions = computed<SelectableUser[]>(() => {
  const keyword = searchText.value.trim().toLowerCase();
  if (!keyword) {
    return props.options;
  }
  if (selectedOption.value && searchText.value === formatOptionLabel(selectedOption.value)) {
    return props.options;
  }
  return props.options.filter(
    (option) =>
      option.userName.toLowerCase().includes(keyword) ||
      option.fullname.toLowerCase().includes(keyword),
  );
});

function optionId(index: number): string {
  return `${listboxId}-opt-${index}`;
}

const activeDescendant = computed<string | undefined>(() =>
  isOpen.value && filteredOptions.value.length > 0 ? optionId(highlightedIndex.value) : undefined,
);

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

function selectOption(option: SelectableUser): void {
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
  // Xóa hết chữ -> bỏ lựa chọn hiện tại.
  if (target.value.trim() === '' && props.modelValue !== null) {
    emit('update:modelValue', null);
  }
}

function handleKeyDown(event: KeyboardEvent): void {
  if (!isOpen.value) {
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      openDropdown();
    }
    // Esc khi dropdown đang đóng -> để nổi lên cho modal cha đóng POP-03.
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
    // Chỉ đóng dropdown, không để modal (POP-03 / POP-02) bắt được phím Esc này.
    event.preventDefault();
    event.stopPropagation();
    closeDropdown();
  } else if (event.key === 'Tab') {
    closeDropdown();
  }
}

function handleClickOutside(event: MouseEvent): void {
  const target = event.target as Node | null;
  if (isOpen.value && containerRef.value && target && !containerRef.value.contains(target)) {
    closeDropdown();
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
  <div ref="containerRef" class="member-select">
    <span class="member-select__icon" aria-hidden="true">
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
      :id="inputId"
      type="text"
      :class="['form-input', 'member-select__input', { 'is-invalid': invalid }]"
      :value="searchText"
      :disabled="disabled || loading"
      :placeholder="loading ? '読み込み中...' : placeholder"
      role="combobox"
      aria-autocomplete="list"
      :aria-expanded="isOpen"
      :aria-controls="listboxId"
      :aria-activedescendant="activeDescendant"
      :aria-invalid="invalid"
      :aria-describedby="describedBy"
      aria-required="true"
      autocomplete="off"
      @focus="openDropdown"
      @click="openDropdown"
      @input="handleInput"
      @keydown="handleKeyDown"
    />
    <button
      type="button"
      class="member-select__toggle"
      :disabled="disabled || loading"
      aria-label="社員候補を開閉"
      title="社員候補を開閉"
      tabindex="-1"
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

    <ul v-if="isOpen" :id="listboxId" role="listbox" class="member-select__dropdown">
      <li v-if="filteredOptions.length === 0" class="member-select__empty">
        {{ options.length === 0 ? '追加できる社員がいません' : '該当する社員がいません' }}
      </li>
      <li
        v-for="(option, index) in filteredOptions"
        :id="optionId(index)"
        :key="option.userId"
        role="option"
        :aria-selected="option.userId === modelValue"
        :class="[
          'member-select__option',
          {
            'is-selected': option.userId === modelValue,
            'is-highlighted': index === highlightedIndex,
          },
        ]"
        @mouseenter="highlightedIndex = index"
        @mousedown.prevent="selectOption(option)"
      >
        <span class="member-select__main">
          <span class="member-select__username">{{ option.userName }}</span>
          <span class="member-select__fullname">({{ option.fullname }})</span>
        </span>
        <span v-if="option.departmentName" class="member-select__dept">
          {{ option.departmentName }}
        </span>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.member-select {
  position: relative;
  width: 100%;
}

.member-select__icon {
  position: absolute;
  left: 10px;
  top: 50%;
  transform: translateY(-50%);
  display: inline-flex;
  color: var(--color-secondary);
  pointer-events: none;
}

.member-select__input {
  padding-left: 34px;
  padding-right: 34px;
  border-color: var(--color-ams-border);
  border-radius: 8px;
  background-color: #ffffff;
  color: var(--color-ams-text);
  font-size: 14px;
  box-shadow: var(--shadow-sm);
}

.member-select__input:focus {
  border-color: var(--color-brand-primary);
}

.member-select__input.is-invalid {
  border-color: var(--color-danger);
}

.member-select__input:disabled {
  background-color: var(--color-ams-surface);
  cursor: not-allowed;
}

.member-select__toggle {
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

.member-select__toggle:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.member-select__dropdown {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  z-index: 30;
  margin: 0;
  padding: 6px 0;
  list-style: none;
  max-height: 240px;
  overflow-y: auto;
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: 8px;
  box-shadow: var(--shadow-lg);
}

.member-select__option {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 12px;
  font-size: 14px;
  color: var(--color-ams-text);
  cursor: pointer;
}

.member-select__option.is-highlighted {
  background-color: var(--color-ams-surface);
}

.member-select__option.is-selected {
  background-color: #e6f0fa;
  color: var(--color-brand-primary);
}

.member-select__main {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  min-width: 0;
}

.member-select__username {
  font-weight: 600;
}

.member-select__fullname {
  font-size: 13px;
  color: var(--color-text-muted);
}

.member-select__dept {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

.member-select__empty {
  padding: 10px 12px;
  font-size: 13px;
  color: var(--color-text-muted);
  text-align: center;
}
</style>
