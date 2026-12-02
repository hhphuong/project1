import { computed, ref } from 'vue';
import type { CurrentUserInfo, UserRole } from '@/types/attendance';

const CURRENT_USER_STORAGE_KEY = 'currentUser';

// TODO(SCR-01): Replace fallback with authStore once SCR-01 is merged
const DEV_FALLBACK_MANAGER: CurrentUserInfo = {
  userId: 1,
  userName: 'sato kenji',
  fullname: '佐藤 健司',
  role: 'MANAGER',
  departmentId: 1,
};

function normalizeRole(rawRole: unknown): UserRole {
  return String(rawRole ?? '').trim().toUpperCase() === 'MANAGER' ? 'MANAGER' : 'STAFF';
}

function readStoredUser(): CurrentUserInfo {
  try {
    const raw = localStorage.getItem(CURRENT_USER_STORAGE_KEY);
    if (!raw) {
      return DEV_FALLBACK_MANAGER;
    }

    const parsed: unknown = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') {
      return DEV_FALLBACK_MANAGER;
    }

    const record = parsed as Record<string, unknown>;
    const userId = Number(record.userId);
    if (!Number.isFinite(userId) || userId <= 0) {
      return DEV_FALLBACK_MANAGER;
    }

    return {
      userId,
      userName: String(record.userName ?? DEV_FALLBACK_MANAGER.userName),
      fullname: String(record.fullname ?? DEV_FALLBACK_MANAGER.fullname),
      role: normalizeRole(record.role),
      departmentId: Number(record.departmentId ?? DEV_FALLBACK_MANAGER.departmentId),
    };
  } catch {
    return DEV_FALLBACK_MANAGER;
  }
}

export function useCurrentUser() {
  const currentUser = ref<CurrentUserInfo>(readStoredUser());
  const isManager = computed(() => currentUser.value.role === 'MANAGER');

  function getCurrentUser(): CurrentUserInfo {
    const user = readStoredUser();
    currentUser.value = user;
    return user;
  }

  return {
    currentUser,
    isManager,
    getCurrentUser,
  };
}
