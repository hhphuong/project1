import { createRouter, createWebHistory } from 'vue-router';
import { useCurrentUser } from '@/composables/useCurrentUser';
import { useNotification } from '@/composables/useNotification';
import type { UserRole } from '@/types/attendance';
import HomeView from '@/views/HomeView.vue';

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean;
    roles?: UserRole[];
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
    },
    {
      path: '/products',
      name: 'products',
      component: () => import('@/views/ProductListView.vue'),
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
  ],
});

router.beforeEach((to) => {
  const allowedRoles = to.meta.roles;
  if (!allowedRoles || allowedRoles.length === 0) {
    return true;
  }

  const { getCurrentUser } = useCurrentUser();
  const user = getCurrentUser();
  if (!allowedRoles.includes(user.role)) {
    const { notifyError } = useNotification();
    notifyError('この画面にアクセスする権限がありません。');

    const hasAttendanceRoute = router
      .getRoutes()
      .some((route) => route.path === '/attendance');
    return hasAttendanceRoute ? '/attendance' : '/';
  }

  return true;
});

export default router;
