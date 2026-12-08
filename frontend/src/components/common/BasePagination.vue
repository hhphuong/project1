<script setup lang="ts">
import { computed } from 'vue';

interface Props {
  page: number;
  totalPages: number;
  disabled?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
  disabled: false,
});

const emit = defineEmits<{
  (e: 'update:page', value: number): void;
}>();

type PageItem = number | 'ellipsis-left' | 'ellipsis-right';

const pageItems = computed<PageItem[]>(() => {
  const total = props.totalPages;
  const current = props.page;

  if (total <= 1) {
    return total === 1 ? [1] : [];
  }

  if (total <= 7) {
    return Array.from({ length: total }, (_, idx) => idx + 1);
  }

  const items: PageItem[] = [1];
  const start = Math.max(2, current - 1);
  const end = Math.min(total - 1, current + 1);

  if (start > 2) {
    items.push('ellipsis-left');
  }

  for (let p = start; p <= end; p += 1) {
    items.push(p);
  }

  if (end < total - 1) {
    items.push('ellipsis-right');
  }

  items.push(total);
  return items;
});

function goToPage(target: number): void {
  if (props.disabled) {
    return;
  }
  if (target < 1 || target > props.totalPages || target === props.page) {
    return;
  }
  emit('update:page', target);
}
</script>

<template>
  <nav v-if="totalPages >= 1" class="pagination" aria-label="ページネーション">
    <button
      type="button"
      class="page-btn page-btn--nav"
      :disabled="disabled || page <= 1"
      aria-label="前のページ"
      title="前のページ"
      @click="goToPage(page - 1)"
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

    <template v-for="item in pageItems" :key="String(item)">
      <span v-if="typeof item === 'string'" class="page-ellipsis" aria-hidden="true">...</span>
      <button
        v-else
        type="button"
        :class="['page-btn', { 'is-active': item === page }]"
        :disabled="disabled"
        :aria-current="item === page ? 'page' : undefined"
        @click="goToPage(item)"
      >
        {{ item }}
      </button>
    </template>

    <button
      type="button"
      class="page-btn page-btn--nav"
      :disabled="disabled || page >= totalPages"
      aria-label="次のページ"
      title="次のページ"
      @click="goToPage(page + 1)"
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
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 20px;
}

.page-btn {
  min-width: 34px;
  height: 34px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background-color: var(--color-surface);
  color: var(--color-text);
  font-family: inherit;
  font-size: var(--font-size-body);
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease;
}

.page-btn:hover:not(:disabled):not(.is-active) {
  background-color: var(--color-ams-surface);
  border-color: var(--color-secondary);
}

.page-btn.is-active {
  background-color: var(--color-brand-primary);
  border-color: var(--color-brand-primary);
  color: #ffffff;
  font-weight: 700;
}

.page-btn:disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
  opacity: 0.6;
}

.page-ellipsis {
  padding: 0 4px;
  color: var(--color-text-muted);
  font-size: 14px;
}
</style>
