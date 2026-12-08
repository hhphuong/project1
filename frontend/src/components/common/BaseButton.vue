<script setup lang="ts">
interface Props {
  variant?: 'primary' | 'secondary' | 'danger';
  type?: 'button' | 'submit' | 'reset';
  loading?: boolean;
  disabled?: boolean;
  /** Nút chiếm toàn bộ chiều rộng khung chứa. */
  block?: boolean;
  /** Nhãn hiển thị khi loading. */
  loadingText?: string;
}

withDefaults(defineProps<Props>(), {
  variant: 'primary',
  type: 'button',
  loading: false,
  disabled: false,
  block: false,
  loadingText: 'Processing...',
});
</script>

<template>
  <button
    :type="type"
    :disabled="disabled || loading"
    :aria-busy="loading"
    :class="['base-btn', `base-btn--${variant}`, { 'base-btn--block': block }]"
  >
    <span v-if="loading">{{ loadingText }}</span>
    <slot v-else />
  </button>
</template>

<style scoped>
.base-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: var(--control-height);
  padding: 8px 16px;
  border-radius: var(--radius-md);
  border: 1px solid transparent;
  font-family: inherit;
  font-size: var(--font-size-body);
  font-weight: 600;
  line-height: 1.4;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease,
    color 0.15s ease,
    opacity 0.15s ease;
}

.base-btn:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.base-btn--block {
  display: flex;
  width: 100%;
}

.base-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.base-btn--primary {
  background-color: var(--color-primary);
  color: #ffffff;
}

.base-btn--primary:hover:not(:disabled) {
  background-color: var(--color-primary-hover);
}

.base-btn--secondary {
  background-color: var(--color-surface);
  border-color: var(--color-border);
  color: var(--color-deep-ocean);
}

.base-btn--secondary:hover:not(:disabled) {
  background-color: var(--color-bg);
  border-color: var(--color-secondary);
}

.base-btn--danger {
  background-color: var(--color-danger);
  color: #ffffff;
}

.base-btn--danger:hover:not(:disabled) {
  background-color: var(--color-danger-hover);
}
</style>
