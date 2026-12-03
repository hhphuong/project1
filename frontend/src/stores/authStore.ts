import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { authApi } from '@/api/authApi';
import { TOKEN_STORAGE_KEY } from '@/api/axiosClient';
import type { LoginRequest, Role, UserInfo } from '@/types/auth';

/**
 * Key mà composable useCurrentUser (SCR-05) đang đọc. authStore ghi user thật vào đây sau khi
 * đăng nhập / F5 để các màn khác lấy đúng người đang đăng nhập thay vì user dev mặc định.
 */
const CURRENT_USER_STORAGE_KEY = 'currentUser';

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem(TOKEN_STORAGE_KEY));
  // Nguồn chính là memory; khi F5 router guard gọi lại API-03 (/auth/me) để lấy thông tin mới nhất.
  const user = ref<UserInfo | null>(null);
  const isLoggingOut = ref<boolean>(false);

  const isAuthenticated = computed<boolean>(() => !!token.value && !!user.value);
  const role = computed<Role | null>(() => user.value?.role ?? null);

  function setUser(info: UserInfo): void {
    user.value = info;
    localStorage.setItem(CURRENT_USER_STORAGE_KEY, JSON.stringify(info));
  }

  async function login(payload: LoginRequest): Promise<UserInfo> {
    const result = await authApi.login(payload);
    token.value = result.accessToken;
    localStorage.setItem(TOKEN_STORAGE_KEY, result.accessToken);
    setUser(result.user);
    return result.user;
  }

  async function fetchMe(): Promise<UserInfo> {
    const me = await authApi.me();
    setUser(me);
    return me;
  }

  function clearSession(): void {
    token.value = null;
    user.value = null;
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(CURRENT_USER_STORAGE_KEY);
  }

  /**
   * API-02: đăng xuất. Luôn dọn state local (kể cả khi API trả 401 / lỗi mạng / 5xx);
   * lỗi được ném lại để component quyết định có hiển thị thông báo hay không.
   */
  async function logout(): Promise<void> {
    if (isLoggingOut.value) {
      return;
    }
    // Không còn token -> không cần gọi API, chỉ dọn state.
    if (!token.value) {
      clearSession();
      return;
    }

    isLoggingOut.value = true;
    try {
      await authApi.logout();
    } finally {
      clearSession();
      isLoggingOut.value = false;
    }
  }

  return {
    token,
    user,
    isAuthenticated,
    role,
    isLoggingOut,
    login,
    fetchMe,
    logout,
    clearSession,
  };
});
