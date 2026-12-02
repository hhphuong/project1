<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue';
import type { SelectableUser } from '@/types/project';

/**
 * POP-03: ô chọn / tìm kiếm **nhiều** nhân viên (multi-select dạng chip) cho trường `社員`.
 * - Người đã chọn hiển thị thành chip (có nút `×`) ngay trong ô; dropdown giữ mở sau mỗi lần chọn.
 * - Lọc phía client theo userName / fullname.
 * - Bàn phím: ↑/↓ di chuyển, Enter chọn/bỏ chọn, Backspace (ô trống) bỏ chip cuối, Esc đóng dropdown.
 * Label + dấu `*` bắt buộc do component cha hiển thị (truyền `inputId` để `<label for>` trỏ đúng ô nhập).
 */
interface Props {
  /** Danh sách userId đã chọn (theo thứ tự chọn). */
  modelValue: number[];
  options: SelectableUser[];
  inputId: string;
  disabled?: boolean;
  loading?: boolean;
  invalid?: boolean;
  /** id của helper text / error message để gắn aria-describedby. */
  describedBy?: string;
  placeholder?: string;
  /** Số người tối đa được chọn trong 1 lần (khớp giới hạn API-16). */
  maxSelected?: number;
}

const props = withDefaults(defineProps<Props>(), {
  disabled: false,
  loading: false,
  invalid: false,
  describedBy: undefined,
  placeholder: '社員を選択または検索...',
  maxSelected: 100,
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: number[]): void;
}>();

const listboxId = `member-select-listbox-${useId()}`;

const containerRef = ref<HTMLElement | null>(null);
const inputRef = ref<HTMLInputElement | null>(null);
const isOpen = ref<boolean>(false);
const searchText = ref<string>('');
const highlightedIndex = ref<number>(0);

const isDisabled = computed<boolean>(() => props.disabled || props.loading);

const selectedSet = computed<Set<number>>(() => new Set(props.modelValue));

/** Chip theo đúng thứ tự chọn; bỏ qua id không còn trong options (cha sẽ tự dọn). */
const selectedOptions = computed<SelectableUser[]>(() =>
  props.modelValue
    .map((id) => props.options.find((opt) => opt.userId === id))
    .filter((opt): opt is SelectableUser => opt !== undefined),
);

const limitReached = computed<boolean>(() => props.modelValue.length >= props.maxSelected);

const filteredOptions = computed<SelectableUser[]>(() => {
  const keyword = searchText.value.trim().toLowerCase();
  if (!keyword) {
    return props.options;
  }
  return props.options.filter(
    (option) =>
      option.userName.toLowerCase().includes(keyword) ||
      option.fullname.toLowerCase().includes(keyword),
  );
});

function isSelected(option: SelectableUser): boolean {
  return selectedSet.value.has(option.userId);
}

/** Đã đủ số lượng tối đa -> chỉ được bỏ chọn, không chọn thêm. */
function isOptionDisabled(option: SelectableUser): boolean {
  return limitReached.value && !isSelected(option);
}

function optionId(index: number): string {
  return `${listboxId}-opt-${index}`;
}

const activeDescendant = computed<string | undefined>(() =>
  isOpen.value && filteredOptions.value.length > 0 ? optionId(highlightedIndex.value) : undefined,
);

function focusInput(): void {
  if (!isDisabled.value) {
    inputRef.value?.focus();
  }
}

function openDropdown(): void {
  if (isDisabled.value || isOpen.value) {
    return;
  }
  isOpen.value = true;
  highlightedIndex.value = 0;
}

function closeDropdown(): void {
  isOpen.value = false;
  searchText.value = '';
}

function toggleOption(option: SelectableUser): void {
  if (isSelected(option)) {
    emit(
      'update:modelValue',
      props.modelValue.filter((id) => id !== option.userId),
    );
  } else if (!isOptionDisabled(option)) {
    emit('update:modelValue', [...props.modelValue, option.userId]);
  } else {
    return;
  }
  // Đang lọc theo từ khóa -> xóa từ khóa để gõ tìm người tiếp theo; dropdown vẫn mở.
  if (searchText.value) {
    searchText.value = '';
    highlightedIndex.value = Math.max(
      props.options.findIndex((opt) => opt.userId === option.userId),
      0,
    );
  }
}

function removeChip(userId: number): void {
  if (isDisabled.value) {
    return;
  }
  emit(
    'update:modelValue',
    props.modelValue.filter((id) => id !== userId),
  );
  focusInput();
}

function handleInput(event: Event): void {
  searchText.value = (event.target as HTMLInputElement).value;
  isOpen.value = true;
  highlightedIndex.value = 0;
}

function handleKeyDown(event: KeyboardEvent): void {
  // Ô trống + Backspace -> bỏ chip cuối cùng.
  if (event.key === 'Backspace' && searchText.value === '' && props.modelValue.length > 0) {
    event.preventDefault();
    emit('update:modelValue', props.modelValue.slice(0, -1));
    return;
  }

  if (!isOpen.value) {
    if (event.key === 'ArrowDown' || event.key === 'Enter') {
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
    // Không submit form; chỉ chọn / bỏ chọn người đang được tô sáng.
    event.preventDefault();
    const picked = list[highlightedIndex.value];
    if (picked) {
      toggleOption(picked);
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
    <div
      :class="[
        'member-select__control',
        { 'is-invalid': invalid, 'is-disabled': isDisabled, 'is-focused': isOpen },
      ]"
      @mousedown.self.prevent="focusInput"
    >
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

      <span v-for="option in selectedOptions" :key="option.userId" class="member-chip">
        <span class="member-chip__label" :title="option.fullname">{{ option.userName }}</span>
        <button
          type="button"
          class="member-chip__remove"
          tabindex="-1"
          :disabled="isDisabled"
          :aria-label="`${option.userName}を選択から外す`"
          :title="`${option.userName}を選択から外す`"
          @mousedown.prevent
          @click="removeChip(option.userId)"
        >
          <svg
            width="12"
            height="12"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </span>

      <input
        :id="inputId"
        ref="inputRef"
        type="text"
        class="member-select__input"
        :value="searchText"
        :disabled="isDisabled"
        :placeholder="loading ? '読み込み中...' : selectedOptions.length === 0 ? placeholder : ''"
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
        :disabled="isDisabled"
        aria-label="社員候補を開閉"
        title="社員候補を開閉"
        tabindex="-1"
        @mousedown.prevent
        @click="isOpen ? closeDropdown() : (focusInput(), openDropdown())"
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
    </div>

    <ul
      v-if="isOpen"
      :id="listboxId"
      role="listbox"
      aria-multiselectable="true"
      class="member-select__dropdown"
    >
      <li v-if="limitReached" class="member-select__notice" aria-live="polite">
        一度に追加できるのは{{ maxSelected }}名までです。
      </li>
      <li v-if="filteredOptions.length === 0" class="member-select__empty">
        {{ options.length === 0 ? '追加できる社員がいません' : '該当する社員がいません' }}
      </li>
      <li
        v-for="(option, index) in filteredOptions"
        :id="optionId(index)"
        :key="option.userId"
        role="option"
        :aria-selected="isSelected(option)"
        :aria-disabled="isOptionDisabled(option)"
        :class="[
          'member-select__option',
          {
            'is-selected': isSelected(option),
            'is-highlighted': index === highlightedIndex,
            'is-disabled': isOptionDisabled(option),
          },
        ]"
        @mouseenter="highlightedIndex = index"
        @mousedown.prevent="toggleOption(option)"
      >
        <span class="member-select__check" aria-hidden="true">
          <svg
            v-if="isSelected(option)"
            width="12"
            height="12"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="3"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <polyline points="20 6 9 17 4 12" />
          </svg>
        </span>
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

/* Khung giống input: chứa icon tìm kiếm, các chip và ô gõ (tự xuống dòng khi nhiều chip). */
.member-select__control {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-height: 40px;
  max-height: 132px;
  overflow-y: auto;
  padding: 5px 34px 5px 34px;
  border: 1px solid var(--color-ams-border);
  border-radius: 8px;
  background-color: #ffffff;
  box-shadow: var(--shadow-sm);
  cursor: text;
  transition: border-color 0.15s ease;
}

.member-select__control.is-focused,
.member-select__control:focus-within {
  border-color: var(--color-brand-primary);
}

.member-select__control.is-invalid {
  border-color: var(--color-danger);
}

.member-select__control.is-disabled {
  background-color: var(--color-ams-surface);
  cursor: not-allowed;
}

.member-select__icon {
  position: absolute;
  left: 10px;
  top: 20px;
  transform: translateY(-50%);
  display: inline-flex;
  color: var(--color-secondary);
  pointer-events: none;
}

.member-select__input {
  flex: 1;
  min-width: 120px;
  padding: 4px 0;
  border: none;
  outline: none;
  background: transparent;
  color: var(--color-ams-text);
  font-family: inherit;
  font-size: 14px;
}

.member-select__input:disabled {
  cursor: not-allowed;
}

/* Chip người đã chọn */
.member-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  padding: 2px 4px 2px 10px;
  border: 1px solid #b7d3ec;
  border-radius: 999px;
  background-color: #e6f0fa;
  color: var(--color-brand-primary);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
}

.member-chip__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member-chip__remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: var(--color-brand-primary);
  cursor: pointer;
  flex-shrink: 0;
}

.member-chip__remove:hover:not(:disabled) {
  background-color: #cfe1f3;
}

.member-chip__remove:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.member-select__toggle {
  position: absolute;
  right: 6px;
  top: 20px;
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
  align-items: center;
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

.member-select__option.is-disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
}

/* Ô đánh dấu dạng checkbox */
.member-select__check {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  border: 1px solid var(--color-ams-border);
  border-radius: 4px;
  background-color: #ffffff;
  flex-shrink: 0;
}

.member-select__option.is-selected .member-select__check {
  border-color: var(--color-brand-primary);
  background-color: var(--color-brand-primary);
  color: #ffffff;
}

.member-select__main {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  flex: 1;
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

.member-select__empty,
.member-select__notice {
  padding: 10px 12px;
  font-size: 13px;
  color: var(--color-text-muted);
  text-align: center;
}

.member-select__notice {
  color: var(--color-warning);
}
</style>
