<script setup lang="ts">
import { computed } from 'vue';
import { useAuthStore } from '@/stores/authStore';

/**
 * Top Header dùng chung cho mọi màn sau đăng nhập: hiển thị tài khoản đang đăng nhập.
 * Dữ liệu lấy từ authStore (API-01 / API-03), không gọi API riêng.
 */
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
  justify-content: flex-end;
  height: 56px;
  padding: 0 24px;
  border-bottom: 1px solid var(--color-ams-border);
  background-color: #ffffff;
}

.user-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
  padding: 4px 12px 4px 4px;
  border: 1px solid var(--color-ams-border);
  border-radius: 999px;
  background-color: var(--color-ams-surface);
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
</style>
