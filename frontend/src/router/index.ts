import { createRouter, createWebHistory } from 'vue-router';
import { useNotification } from '@/composables/useNotification';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type { Role } from '@/types/auth';

declare module 'vue-router' {
  interface RouteMeta {
    /** Route không cần đăng nhập (VD: /login). Mọi route khác mặc định yêu cầu đăng nhập. */
    public?: boolean;
    /** 'blank' = không hiển thị header/khung chung của App. */
    layout?: 'blank';
    /** Đánh dấu tường minh route cần đăng nhập (mặc định đã bắt buộc với route không public). */
    requiresAuth?: boolean;
    /** Giới hạn role được vào; bỏ trống = mọi user đã đăng nhập. */
    roles?: Role[];
  }
}

/** Màn hình chính sau khi đăng nhập (SCR-02). */
export const HOME_PATH = '/daily-logs';

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { public: true, layout: 'blank' },
    },
    {
      path: '/',
      redirect: HOME_PATH,
    },
    {
      path: HOME_PATH,
      name: 'daily-logs',
      component: () => import('@/views/AttendanceListView.vue'),
      meta: {
        requiresAuth: true,
        roles: ['STAFF', 'MANAGER'],
      },
    },
    {
      path: '/daily-logs/:workDate(\\d{4}-\\d{2}-\\d{2})',
      name: 'daily-log-edit',
      component: () => import('@/views/DailyLogEditView.vue'),
      meta: {
        requiresAuth: true,
      },
    },
    {
      path: '/products',
      name: 'products',
      component: () => import('@/views/ProductListView.vue'),
    },
    {
      path: '/projects',
      name: 'projects',
      component: () => import('@/views/ProjectListView.vue'),
      meta: {
        requiresAuth: true,
        roles: ['STAFF', 'MANAGER'],
      },
    },
    {
      path: '/manager/attendance',
      name: 'manager-attendance',
      component: () => import('@/views/ManagerAttendanceView.vue'),
      meta: {
        requiresAuth: true,
        roles: ['MANAGER'],
      },
    },
    {
      path: '/reports/man-hours',
      name: 'man-hours-report',
      component: () => import('@/views/ManHoursReportView.vue'),
      meta: {
        requiresAuth: true,
        roles: ['MANAGER'],
        title: '工数集計',
      },
    },
  ],
});

router.beforeEach(async (to) => {
  const authStore = useAuthStore();

  // Có token nhưng chưa có thông tin user (mở tab mới / F5) -> kiểm tra phiên qua API-03.
  if (authStore.token && !authStore.user) {
    try {
      await authStore.fetchMe();
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 401) {
        authStore.clearSession();
      }
      // Lỗi mạng/5xx: giữ token, coi như chưa đăng nhập ở lần điều hướng này.
    }
  }

  if (to.meta.public) {
    if (to.name === 'login' && authStore.isAuthenticated) {
      return HOME_PATH;
    }
    return true;
  }

  if (!authStore.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } };
  }

  const roles = to.meta.roles;
  if (roles && roles.length > 0 && (!authStore.role || !roles.includes(authStore.role))) {
    const { notifyError } = useNotification();
    notifyError('この画面にアクセスする権限がありません。');
    return HOME_PATH;
  }

  return true;
});

export default router;
