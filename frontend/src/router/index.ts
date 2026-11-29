import { createRouter, createWebHistory } from 'vue-router';
import HomeView from '@/views/HomeView.vue';
import { ApiError } from '@/api/apiError';
import { useAuthStore } from '@/stores/authStore';
import type { Role } from '@/types/auth';

declare module 'vue-router' {
  interface RouteMeta {
    /** Route không cần đăng nhập (VD: /login). */
    public?: boolean;
    /** 'blank' = không hiển thị header/khung chung của App. */
    layout?: 'blank';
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
      // TODO (SCR-02): thay HomeView bằng view danh sách chấm công tháng.
      component: HomeView,
    },
    {
      path: '/products',
      name: 'products',
      component: () => import('@/views/ProductListView.vue'),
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
      if (err instanceof ApiError && err.status === 401) {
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
  if (roles && (!authStore.role || !roles.includes(authStore.role))) {
    return HOME_PATH;
  }

  return true;
});

export default router;
