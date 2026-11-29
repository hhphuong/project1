import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { authApi } from '@/api/authApi';
import { TOKEN_STORAGE_KEY } from '@/api/axiosClient';
import type { LoginRequest, Role, UserInfo } from '@/types/auth';

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem(TOKEN_STORAGE_KEY));
  // Chỉ giữ trong memory; khi F5 router guard gọi lại API-03 (/auth/me) để lấy thông tin mới nhất.
  const user = ref<UserInfo | null>(null);

  const isAuthenticated = computed<boolean>(() => !!token.value && !!user.value);
  const role = computed<Role | null>(() => user.value?.role ?? null);

  async function login(payload: LoginRequest): Promise<UserInfo> {
    const result = await authApi.login(payload);
    token.value = result.accessToken;
    localStorage.setItem(TOKEN_STORAGE_KEY, result.accessToken);
    user.value = result.user;
    return result.user;
  }

  async function fetchMe(): Promise<UserInfo> {
    const me = await authApi.me();
    user.value = me;
    return me;
  }

  function clearSession(): void {
    token.value = null;
    user.value = null;
    localStorage.removeItem(TOKEN_STORAGE_KEY);
  }

  return {
    token,
    user,
    isAuthenticated,
    role,
    login,
    fetchMe,
    clearSession,
  };
});
