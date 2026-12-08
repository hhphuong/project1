<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { projectApi } from '@/api/projectApi';
import { type ProjectStatusFilter, statusToIsActive } from '@/stores/projectStore';
import { ApiClientError } from '@/types/api';
import type { ProjectSummary } from '@/types/project';

/**
 * SCR-04: ô tìm kiếm dự án dạng combobox (autocomplete).
 * - Gõ -> sau 300ms gọi API-12 (size = 8) và hiện danh sách gợi ý (đã lọc theo quyền của user,
 *   chỉ dự án mình quản lý khi `managedOnly` — bộ lọc `管理中`, và theo trạng thái `status`
 *   — bộ lọc `状態`).
 * - Click / ↑↓ + Enter vào gợi ý -> emit `select` (màn cha chỉ hiện card của dự án đó).
 * - Enter khi không chọn gợi ý, hoặc bấm 🔍 -> emit `search` (màn cha lọc lưới card).
 * - Nút × hoặc xóa hết chữ -> emit `clear`.
 */
interface Props {
  modelValue: string;
  maxLength?: number;
  label?: string;
  /** Bộ lọc `管理中` đang bật -> chỉ gợi ý dự án currentUser là manager. */
  managedOnly?: boolean;
  /** Bộ lọc `状態`: `all` = すべて, `active` = 稼働中, `ended` = 終了. */
  status?: ProjectStatusFilter;
}

const props = withDefaults(defineProps<Props>(), {
  maxLength: 100,
  label: 'プロジェクト名',
  managedOnly: false,
  status: 'all',
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void;
  (e: 'select', project: ProjectSummary): void;
  (e: 'search', keyword: string): void;
  (e: 'clear'): void;
}>();

const SUGGEST_DEBOUNCE_MS = 300;
const SUGGEST_SIZE = 8;
const INPUT_ID = 'project-search-input';
const LISTBOX_ID = 'project-search-listbox';

const containerRef = ref<HTMLElement | null>(null);
const isOpen = ref<boolean>(false);
const suggestions = ref<ProjectSummary[]>([]);
const loading = ref<boolean>(false);
const suggestError = ref<boolean>(false);
/** -1 = chưa chọn gợi ý nào (Enter sẽ lọc lưới thay vì mở popup). */
const highlightedIndex = ref<number>(-1);
/** Từ khóa ứng với danh sách gợi ý đang hiển thị (dùng để tô đậm). */
const suggestedKeyword = ref<string>('');

let debounceTimer: ReturnType<typeof setTimeout> | null = null;
let requestSeq = 0;

// Đổi bộ lọc `表示` / `状態` -> bỏ gợi ý cũ (đã tải theo bộ lọc trước), lần focus / gõ sau sẽ tải lại.
watch(
  () => [props.managedOnly, props.status] as const,
  () => {
    requestSeq += 1;
    suggestions.value = [];
    suggestedKeyword.value = '';
    highlightedIndex.value = -1;
    isOpen.value = false;
  },
);

const trimmedText = computed<string>(() => props.modelValue.trim());

const activeDescendant = computed<string | undefined>(() =>
  isOpen.value && highlightedIndex.value >= 0
    ? `${LISTBOX_ID}-option-${highlightedIndex.value}`
    : undefined,
);

function cancelDebounce(): void {
  if (debounceTimer !== null) {
    clearTimeout(debounceTimer);
    debounceTimer = null;
  }
}

function resetSuggestions(): void {
  requestSeq += 1;
  suggestions.value = [];
  loading.value = false;
  suggestError.value = false;
  highlightedIndex.value = -1;
}

async function fetchSuggestions(keyword: string): Promise<void> {
  const seq = ++requestSeq;
  loading.value = true;
  suggestError.value = false;
  try {
    const result = await projectApi.getProjects({
      keyword,
      managedOnly: props.managedOnly || undefined,
      isActive: statusToIsActive(props.status),
      // Cùng thứ tự với lưới card: dự án mới thêm đứng trước.
      sort: 'NEWEST',
      page: 1,
      size: SUGGEST_SIZE,
    });
    if (seq !== requestSeq) {
      return;
    }
    suggestions.value = result.projects;
    suggestedKeyword.value = keyword;
    highlightedIndex.value = -1;
  } catch (err) {
    if (seq !== requestSeq) {
      return;
    }
    suggestions.value = [];
    // 401 đã được axiosClient xử lý; lỗi khác chỉ báo trong dropdown, không bắn toast mỗi lần gõ.
    suggestError.value = !(err instanceof ApiClientError && err.status === 401);
  } finally {
    if (seq === requestSeq) {
      loading.value = false;
    }
  }
}

function scheduleSuggest(): void {
  cancelDebounce();
  const keyword = trimmedText.value;
  if (!keyword) {
    resetSuggestions();
    isOpen.value = false;
    return;
  }
  isOpen.value = true;
  loading.value = true;
  debounceTimer = setTimeout(() => {
    debounceTimer = null;
    void fetchSuggestions(keyword);
  }, SUGGEST_DEBOUNCE_MS);
}

function closeDropdown(): void {
  cancelDebounce();
  isOpen.value = false;
  highlightedIndex.value = -1;
}

function handleInput(event: Event): void {
  const value = (event.target as HTMLInputElement).value;
  emit('update:modelValue', value);
  // modelValue chỉ cập nhật sau khi cha nhận event -> dùng value trực tiếp.
  if (!value.trim()) {
    cancelDebounce();
    resetSuggestions();
    isOpen.value = false;
    emit('clear');
    return;
  }
  cancelDebounce();
  isOpen.value = true;
  loading.value = true;
  debounceTimer = setTimeout(() => {
    debounceTimer = null;
    void fetchSuggestions(value.trim());
  }, SUGGEST_DEBOUNCE_MS);
}

function handleFocus(): void {
  // Quay lại ô tìm kiếm khi đã có chữ -> mở lại gợi ý.
  if (trimmedText.value && !isOpen.value) {
    if (suggestedKeyword.value === trimmedText.value && suggestions.value.length > 0) {
      isOpen.value = true;
    } else {
      scheduleSuggest();
    }
  }
}

function selectSuggestion(project: ProjectSummary): void {
  closeDropdown();
  emit('select', project);
}

function submitSearch(): void {
  closeDropdown();
  emit('search', trimmedText.value);
}

function handleClear(): void {
  cancelDebounce();
  resetSuggestions();
  isOpen.value = false;
  emit('update:modelValue', '');
  emit('clear');
}

function handleKeyDown(event: KeyboardEvent): void {
  const list = suggestions.value;

  if (event.key === 'ArrowDown') {
    event.preventDefault();
    if (!isOpen.value) {
      handleFocus();
      return;
    }
    if (list.length > 0) {
      highlightedIndex.value = (highlightedIndex.value + 1) % list.length;
    }
  } else if (event.key === 'ArrowUp') {
    event.preventDefault();
    if (isOpen.value && list.length > 0) {
      highlightedIndex.value =
        highlightedIndex.value <= 0 ? list.length - 1 : highlightedIndex.value - 1;
    }
  } else if (event.key === 'Enter') {
    event.preventDefault();
    const picked = isOpen.value ? list[highlightedIndex.value] : undefined;
    if (picked) {
      selectSuggestion(picked);
    } else {
      submitSearch();
    }
  } else if (event.key === 'Escape') {
    if (isOpen.value) {
      event.preventDefault();
      closeDropdown();
    }
  }
}

/** Tách tên dự án thành các đoạn để tô đậm phần khớp từ khóa (không dùng v-html). */
function highlightParts(text: string): { text: string; match: boolean }[] {
  const keyword = suggestedKeyword.value;
  if (!keyword) {
    return [{ text, match: false }];
  }
  const lowerText = text.toLowerCase();
  const lowerKeyword = keyword.toLowerCase();
  const parts: { text: string; match: boolean }[] = [];
  let cursor = 0;
  let index = lowerText.indexOf(lowerKeyword, cursor);
  while (index !== -1 && lowerKeyword.length > 0) {
    if (index > cursor) {
      parts.push({ text: text.slice(cursor, index), match: false });
    }
    parts.push({ text: text.slice(index, index + keyword.length), match: true });
    cursor = index + keyword.length;
    index = lowerText.indexOf(lowerKeyword, cursor);
  }
  if (cursor < text.length) {
    parts.push({ text: text.slice(cursor), match: false });
  }
  return parts;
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
  cancelDebounce();
  requestSeq += 1;
  document.removeEventListener('mousedown', handleClickOutside);
});
</script>

<template>
  <div ref="containerRef" class="project-search">
    <label :for="INPUT_ID" class="project-search__label">{{ label }}</label>
    <div class="project-search__control">
      <input
        :id="INPUT_ID"
        type="text"
        class="form-input project-search__input"
        :value="modelValue"
        :maxlength="maxLength"
        placeholder="プロジェクト名で検索"
        role="combobox"
        aria-autocomplete="list"
        :aria-expanded="isOpen"
        :aria-controls="LISTBOX_ID"
        :aria-activedescendant="activeDescendant"
        autocomplete="off"
        @input="handleInput"
        @focus="handleFocus"
        @keydown="handleKeyDown"
      />

      <button
        v-if="modelValue.length > 0"
        type="button"
        class="project-search__btn project-search__btn--clear"
        aria-label="検索条件をクリア"
        title="検索条件をクリア"
        @click="handleClear"
      >
        <svg
          width="14"
          height="14"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <line x1="18" y1="6" x2="6" y2="18" />
          <line x1="6" y1="6" x2="18" y2="18" />
        </svg>
      </button>

      <button
        type="button"
        class="project-search__btn project-search__btn--search"
        aria-label="検索"
        title="検索"
        @click="submitSearch"
      >
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <circle cx="11" cy="11" r="7" />
          <line x1="21" y1="21" x2="16.65" y2="16.65" />
        </svg>
      </button>

      <ul v-if="isOpen" :id="LISTBOX_ID" role="listbox" class="project-search__dropdown">
        <li v-if="loading" class="project-search__status" role="status">検索中...</li>
        <li v-else-if="suggestError" class="project-search__status project-search__status--error">
          候補の取得に失敗しました
        </li>
        <li v-else-if="suggestions.length === 0" class="project-search__status">
          該当するプロジェクトがありません
        </li>
        <template v-else>
          <li
            v-for="(project, index) in suggestions"
            :id="`${LISTBOX_ID}-option-${index}`"
            :key="project.projectId"
            role="option"
            :aria-selected="index === highlightedIndex"
            :class="['project-search__option', { 'is-highlighted': index === highlightedIndex }]"
            @mouseenter="highlightedIndex = index"
            @mousedown.prevent="selectSuggestion(project)"
          >
            <span class="project-search__option-main">
              <span class="project-search__name">
                <template v-for="(part, partIndex) in highlightParts(project.projectName)">
                  <mark v-if="part.match" :key="`m-${partIndex}`" class="project-search__mark">{{
                    part.text
                  }}</mark>
                  <template v-else>{{ part.text }}</template>
                </template>
              </span>
              <span class="project-search__code">{{ project.projectCode }}</span>
            </span>
            <span v-if="project.isActive" class="badge badge-success">稼働中</span>
            <span v-else class="badge badge-muted">終了</span>
          </li>
          <li class="project-search__hint" aria-hidden="true">Enter で一覧を絞り込み</li>
        </template>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.project-search {
  display: flex;
  align-items: center;
  gap: 10px;
}

.project-search__label {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
  white-space: nowrap;
}

.project-search__control {
  position: relative;
  width: 320px;
  max-width: 100%;
}

.project-search__input {
  height: var(--control-height);
  padding-right: 64px;
  border-color: var(--color-border);
  border-radius: var(--radius-md);
  background-color: var(--color-surface);
  font-size: var(--font-size-body);
}

.project-search__input:focus {
  border-color: var(--color-brand-primary);
}

.project-search__btn {
  position: absolute;
  top: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  transform: translateY(-50%);
  cursor: pointer;
}

.project-search__btn:hover {
  background-color: var(--color-ams-surface);
}

.project-search__btn--clear {
  right: 34px;
  color: var(--color-disabled);
}

.project-search__btn--search {
  right: 6px;
  color: var(--color-deep-ocean);
}

.project-search__dropdown {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  z-index: 30;
  margin: 0;
  padding: 6px 0;
  list-style: none;
  max-height: 320px;
  overflow-y: auto;
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-radius: 8px;
  box-shadow: var(--shadow-lg);
}

.project-search__option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 12px;
  cursor: pointer;
}

.project-search__option.is-highlighted {
  background-color: var(--color-ams-surface);
}

.project-search__option-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.project-search__name {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-deep-ocean);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-search__mark {
  padding: 0;
  background-color: transparent;
  color: var(--color-brand-primary);
  font-weight: 700;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.project-search__code {
  font-size: 12px;
  color: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}

.project-search__option .badge {
  flex-shrink: 0;
}

.project-search__status {
  padding: 10px 12px;
  font-size: 13px;
  color: var(--color-text-muted);
  text-align: center;
}

.project-search__status--error {
  color: var(--color-danger);
}

.project-search__hint {
  margin-top: 4px;
  padding: 6px 12px 2px;
  border-top: 1px solid var(--color-ams-border);
  font-size: 11px;
  color: var(--color-text-muted);
  text-align: right;
}

@media (max-width: 640px) {
  .project-search {
    flex-direction: column;
    align-items: stretch;
    width: 100%;
  }

  .project-search__control {
    width: 100%;
  }
}
</style>
