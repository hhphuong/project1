<script setup lang="ts">
import { computed } from 'vue';
import { useAuthStore } from '@/stores/authStore';

/**
 * Top Header dùng chung cho mọi màn sau đăng nhập: hiển thị tài khoản đang đăng nhập
 * và nút mở/đóng Sidebar khi ở màn hình hẹp (<= 1024px).
 * Dữ liệu lấy từ authStore (API-01 / API-03), không gọi API riêng.
 */
withDefaults(
  defineProps<{
    sidebarOpen?: boolean;
  }>(),
  {
    sidebarOpen: false,
  },
);

const emit = defineEmits<{
  (e: 'toggle-sidebar'): void;
}>();

const authStore = useAuthStore();

const userName = computed<string>(() => authStore.user?.userName ?? '');

const initial = computed<string>(() => {
  const first = Array.from(userName.value.trim())[0];
  return first ? first.toUpperCase() : '?';
});

const tooltip = computed<string>(() => {
  const user = authStore.user;
  if (!user) {
    return '';
  }
  return [user.fullname, user.departmentName].filter((part) => !!part).join(' / ');
});
</script>

<template>
  <header class="app-header">
    <button
      type="button"
      class="menu-toggle-btn"
      aria-label="メニューを開閉"
      title="メニュー"
      :aria-expanded="sidebarOpen"
      @click="emit('toggle-sidebar')"
    >
      <svg
        width="20"
        height="20"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
      >
        <line x1="3" y1="6" x2="21" y2="6" />
        <line x1="3" y1="12" x2="21" y2="12" />
        <line x1="3" y1="18" x2="21" y2="18" />
      </svg>
    </button>

    <div v-if="authStore.user" class="user-pill" :title="tooltip">
      <span class="user-pill__avatar" aria-hidden="true">{{ initial }}</span>
      <span class="user-pill__name">{{ userName }}</span>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  position: sticky;
  top: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  height: 56px;
  padding: 0 var(--space-6);
  border-bottom: 1px solid var(--color-border);
  background-color: var(--color-surface);
}

.menu-toggle-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  padding: 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background-color: var(--color-surface);
  color: var(--color-deep-ocean);
  cursor: pointer;
  flex-shrink: 0;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.menu-toggle-btn:hover {
  background-color: var(--color-bg);
  border-color: var(--color-secondary);
}

.menu-toggle-btn:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.user-pill {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
  padding: 4px 12px 4px 4px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background-color: var(--color-bg);
}

.user-pill__avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 999px;
  background-color: var(--color-deep-ocean);
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}

.user-pill__name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--color-deep-ocean);
  font-size: 13px;
  font-weight: 600;
}

@media (max-width: 1024px) {
  .menu-toggle-btn {
    display: inline-flex;
  }
}

@media (max-width: 640px) {
  .app-header {
    padding: 0 var(--space-4);
  }
}
</style>
