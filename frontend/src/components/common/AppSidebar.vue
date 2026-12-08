<script setup lang="ts">
import { computed } from 'vue';
import { RouterLink, useRouter } from 'vue-router';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type { Role } from '@/types/auth';

interface NavItem {
  label: string;
  to: string;
  roles: Role[];
}

interface ResolvedNavItem extends NavItem {
  /** Route chưa được đăng ký (màn hình chưa merge) -> hiển thị disabled. */
  available: boolean;
}

withDefaults(
  defineProps<{
    open?: boolean;
  }>(),
  {
    open: false,
  },
);

const emit = defineEmits<{
  (e: 'close'): void;
}>();

// Thứ tự & role: MANAGER (1. List của mình -> 2. List nhân viên -> 3. Project -> 4. Thống kê); STAFF giữ nguyên.
const NAV_ITEMS: NavItem[] = [
  { label: '勤怠一覧', to: '/daily-logs', roles: ['STAFF', 'MANAGER'] },
  { label: '社員勤怠情報', to: '/manager/attendance', roles: ['MANAGER'] },
  { label: 'プロジェクト', to: '/projects', roles: ['STAFF', 'MANAGER'] },
  { label: '工数集計', to: '/reports/man-hours', roles: ['MANAGER'] },
];

const router = useRouter();
const authStore = useAuthStore();
const { notifySuccess, notifyError } = useNotification();

const navItems = computed<ResolvedNavItem[]>(() => {
  const role = authStore.role;
  if (!role) {
    return [];
  }
  return NAV_ITEMS.filter((item) => item.roles.includes(role)).map((item) => ({
    ...item,
    available: router.resolve(item.to).matched.length > 0,
  }));
});

async function handleLogout(): Promise<void> {
  try {
    await authStore.logout();
    notifySuccess('ログアウトしました');
  } catch (err) {
    // 401: token đã hết hạn/không hợp lệ -> state đã được dọn, không cần báo lỗi.
    if (!(err instanceof ApiClientError && err.status === 401)) {
      notifyError('ログアウト処理でエラーが発生しました。');
    }
  } finally {
    await router.replace({ name: 'login' });
  }
}
</script>

<template>
  <aside :class="['sidebar', { 'sidebar--open': open }]">
    <div class="sidebar__brand">
      <span class="sidebar__logo" aria-hidden="true">
        <svg
          viewBox="0 0 24 24"
          width="18"
          height="18"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <circle cx="12" cy="12" r="9" />
          <path d="M12 7v5l3 2" />
        </svg>
      </span>
      <span class="sidebar__title">勤怠管理</span>
      <button
        type="button"
        class="sidebar__close-btn"
        aria-label="メニューを閉じる"
        title="閉じる"
        @click="emit('close')"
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
          <line x1="18" y1="6" x2="6" y2="18" />
          <line x1="6" y1="6" x2="18" y2="18" />
        </svg>
      </button>
    </div>

    <nav class="sidebar__nav" aria-label="メインメニュー">
      <template v-for="item in navItems" :key="item.to">
        <RouterLink
          v-if="item.available"
          :to="item.to"
          class="sidebar__link"
          @click="emit('close')"
        >
          {{ item.label }}
        </RouterLink>
        <span
          v-else
          class="sidebar__link sidebar__link--disabled"
          aria-disabled="true"
          title="準備中"
        >
          {{ item.label }}
        </span>
      </template>
    </nav>

    <div class="sidebar__footer">
      <button
        type="button"
        class="sidebar__link sidebar__logout"
        aria-label="ログアウト"
        title="ログアウト"
        :disabled="authStore.isLoggingOut"
        :aria-busy="authStore.isLoggingOut"
        @click="handleLogout"
      >
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
          <polyline points="16 17 21 12 16 7" />
          <line x1="21" y1="12" x2="9" y2="12" />
        </svg>
        <span>{{ authStore.isLoggingOut ? '処理中...' : 'ログアウト' }}</span>
      </button>
    </div>
  </aside>
</template>

<style scoped>
.sidebar {
  position: sticky;
  top: 0;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  width: 220px;
  height: 100vh;
  background-color: var(--color-deep-ocean);
  color: #ffffff;
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 16px;
}

.sidebar__logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-sm);
  background-color: rgba(255, 255, 255, 0.12);
}

.sidebar__title {
  font-size: 16px;
  font-weight: 700;
  flex: 1;
}

.sidebar__close-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: rgba(255, 255, 255, 0.8);
  cursor: pointer;
  flex-shrink: 0;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.sidebar__close-btn:hover {
  background-color: rgba(255, 255, 255, 0.12);
  color: #ffffff;
}

.sidebar__nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  padding: 8px 12px;
  overflow-y: auto;
}

.sidebar__link {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: rgba(255, 255, 255, 0.85);
  font-size: 14px;
  font-weight: 500;
  font-family: inherit;
  text-align: left;
  text-decoration: none;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.sidebar__link:hover:not(:disabled):not(.sidebar__link--disabled) {
  background-color: rgba(255, 255, 255, 0.08);
}

.sidebar__link.router-link-active {
  background-color: var(--color-brand-primary);
  color: #ffffff;
}

.sidebar__link--disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
}

.sidebar__footer {
  padding: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
}

.sidebar__logout:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

@media (max-width: 1024px) {
  .sidebar {
    position: fixed;
    top: 0;
    left: 0;
    bottom: 0;
    z-index: var(--z-drawer);
    transform: translateX(-100%);
    transition: transform 0.22s ease;
    box-shadow: none;
  }

  .sidebar.sidebar--open {
    transform: translateX(0);
    box-shadow: var(--shadow-lg);
  }

  .sidebar__close-btn {
    display: inline-flex;
  }
}
</style>
