<script setup lang="ts">
import { nextTick, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import BaseButton from '@/components/common/BaseButton.vue';
import { useNotification } from '@/composables/useNotification';
import { HOME_PATH } from '@/router';
import { useAuthStore } from '@/stores/authStore';
import { ApiClientError } from '@/types/api';
import type { LoginRequest } from '@/types/auth';

const MESSAGES = {
  userNameRequired: 'アカウントを入力してください',
  passwordRequired: 'パスワードを入力してください',
  invalidCredentials: 'アカウントまたはパスワードが正しくありません',
  invalidInput: '入力内容に誤りがあります',
  loginSuccess: 'ログインしました',
  systemError: 'システムエラーが発生しました。しばらくしてから再度お試しください。',
} as const;

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const { notifySuccess, notifyError } = useNotification();

const form = reactive<LoginRequest>({ userName: '', password: '' });
const errors = reactive<Record<keyof LoginRequest, string>>({ userName: '', password: '' });
const authError = ref('');
const showPassword = ref(false);
const submitting = ref(false);
const passwordInput = ref<HTMLInputElement | null>(null);

function clearFieldError(field: keyof LoginRequest): void {
  errors[field] = '';
  authError.value = '';
}

function validate(): boolean {
  // userName cho phép khoảng trắng ở giữa (VD: 'sato kenji'), chỉ chặn rỗng / toàn khoảng trắng.
  errors.userName = form.userName.trim() ? '' : MESSAGES.userNameRequired;
  errors.password = form.password.trim() ? '' : MESSAGES.passwordRequired;
  return !errors.userName && !errors.password;
}

/** Chỉ chấp nhận đường dẫn nội bộ để tránh open redirect. */
function resolveRedirect(): string {
  const redirect = route.query.redirect;
  if (
    typeof redirect === 'string' &&
    redirect.startsWith('/') &&
    !redirect.startsWith('//') &&
    !redirect.startsWith('/login')
  ) {
    return redirect;
  }
  return HOME_PATH;
}

async function handleError(err: unknown): Promise<void> {
  if (err instanceof ApiClientError) {
    if (err.errorCode === 'INVALID_CREDENTIALS' || err.status === 401) {
      // Giữ userName, xóa password (docs: INVALID_CREDENTIALS).
      authError.value = MESSAGES.invalidCredentials;
      form.password = '';
      await nextTick();
      passwordInput.value?.focus();
      return;
    }

    if (err.errorCode === 'VALIDATION_ERROR' || err.status === 400) {
      const fieldErrors = err.details ?? {};
      errors.userName = fieldErrors.userName ?? '';
      errors.password = fieldErrors.password ?? '';
      if (!errors.userName && !errors.password) {
        authError.value = MESSAGES.invalidInput;
      }
      return;
    }

    if (err.status && err.status < 500) {
      notifyError(err.message);
      return;
    }
  }

  // Lỗi mạng / 5xx: thông báo chung, giữ nguyên dữ liệu đã nhập.
  notifyError(MESSAGES.systemError);
}

async function handleSubmit(): Promise<void> {
  if (submitting.value) {
    return;
  }
  authError.value = '';
  if (!validate()) {
    return;
  }

  submitting.value = true;
  try {
    await authStore.login({ userName: form.userName.trim(), password: form.password });
    notifySuccess(MESSAGES.loginSuccess);
    await router.replace(resolveRedirect());
  } catch (err) {
    await handleError(err);
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <div class="login-page">
    <section class="card login-card" aria-labelledby="login-title">
      <div class="login-icon" aria-hidden="true">
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <circle cx="12" cy="12" r="10" />
          <polyline points="12 6 12 12 16 14" />
        </svg>
      </div>
      <h1 id="login-title" class="login-title">勤怠管理システム</h1>

      <form class="login-form" novalidate @submit.prevent="handleSubmit">
        <div class="form-group">
          <label for="login-user-name" class="form-label">アカウント</label>
          <input
            id="login-user-name"
            v-model="form.userName"
            type="text"
            class="form-input"
            :class="{ 'is-invalid': errors.userName }"
            placeholder="アカウントを入力してください"
            autocomplete="username"
            maxlength="50"
            :aria-invalid="!!errors.userName"
            :aria-describedby="errors.userName ? 'login-user-name-error' : undefined"
            @input="clearFieldError('userName')"
          />
          <p v-if="errors.userName" id="login-user-name-error" class="form-error">
            {{ errors.userName }}
          </p>
        </div>

        <div class="form-group">
          <label for="login-password" class="form-label">パスワード</label>
          <div class="password-field">
            <input
              id="login-password"
              ref="passwordInput"
              v-model="form.password"
              :type="showPassword ? 'text' : 'password'"
              class="form-input password-input"
              :class="{ 'is-invalid': errors.password }"
              placeholder="パスワードを入力してください"
              autocomplete="current-password"
              :aria-invalid="!!errors.password"
              :aria-describedby="errors.password ? 'login-password-error' : undefined"
              @input="clearFieldError('password')"
            />
            <button
              type="button"
              class="toggle-password"
              :aria-label="showPassword ? 'パスワードを非表示' : 'パスワードを表示'"
              :title="showPassword ? 'パスワードを非表示' : 'パスワードを表示'"
              :aria-pressed="showPassword"
              @click="showPassword = !showPassword"
            >
              <svg
                v-if="showPassword"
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
                <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94" />
                <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19" />
                <path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" />
                <line x1="1" y1="1" x2="23" y2="23" />
              </svg>
              <svg
                v-else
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
                <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
                <circle cx="12" cy="12" r="3" />
              </svg>
            </button>
          </div>
          <p v-if="errors.password" id="login-password-error" class="form-error">
            {{ errors.password }}
          </p>
        </div>

        <p v-if="authError" class="auth-error" role="alert">
          <svg
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <circle cx="12" cy="12" r="10" />
            <line x1="12" y1="8" x2="12" y2="12" />
            <line x1="12" y1="16" x2="12.01" y2="16" />
          </svg>
          <span>{{ authError }}</span>
        </p>

        <BaseButton type="submit" block :loading="submitting" loading-text="ログイン中...">
          ログイン
        </BaseButton>
      </form>
    </section>
  </div>
</template>

<style scoped>
/*
 * Token Design System (docs/02-design-system.md) khai báo cục bộ cho màn Login,
 * vì main.css chung chưa được cập nhật. Các biến --color-* / --radius-* ở đây được
 * kế thừa xuống .form-input, .form-error và BaseButton bên trong trang.
 */
.login-page {
  --color-primary: #0055a0;
  --color-primary-hover: #00447f;
  --color-secondary: #438bc4;
  --color-deep-ocean: #12284b;
  --color-text: #334155;
  --color-border: #d5e1ed;
  --color-danger: #ef4444;
  --color-surface: #ffffff;
  --radius-sm: 8px;
  --radius-md: 12px;
  --shadow-sm: 0 1px 2px rgba(18, 40, 75, 0.08);
  --shadow-md: 0 2px 6px rgba(18, 40, 75, 0.1);

  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 48px 16px;
  font-family: 'Noto Sans JP', Arial, sans-serif;
  color: var(--color-text);
  background: linear-gradient(180deg, #e2edf8 0%, #f4f7fb 14%, #f4f7fb 100%);
}

.login-card {
  width: 100%;
  max-width: 440px;
  padding: 36px 32px 32px;
  background-color: #ffffff;
  border: 1px solid #e6edf5;
  border-radius: var(--radius-md);
  box-shadow: 0 4px 16px rgba(18, 40, 75, 0.08);
}

.login-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  margin: 0 auto 16px;
  border-radius: 999px;
  color: var(--color-deep-ocean);
  background-color: #e3eef9;
  box-shadow: 0 0 0 6px rgba(140, 193, 233, 0.2);
}

.login-title {
  margin: 0 0 28px;
  text-align: center;
  font-size: 24px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.login-form .form-group {
  margin-bottom: 16px;
}

.form-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.form-input {
  padding: 11px 14px;
  font-size: 14px;
}

.form-input::placeholder {
  color: #94a3b8;
}

.form-input.is-invalid {
  border-color: var(--color-danger);
}

.form-error {
  margin: 0;
  font-size: 12px;
}

.password-field {
  position: relative;
}

.password-input {
  padding-right: 44px;
}

.toggle-password {
  position: absolute;
  top: 50%;
  right: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  transform: translateY(-50%);
}

.toggle-password:hover {
  color: var(--color-secondary);
  background-color: #f1f6fb;
}

.toggle-password:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 1px;
}

.auth-error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin: 4px 0 16px;
  font-size: 12px;
  text-align: center;
  color: var(--color-danger);
}

.auth-error svg {
  flex-shrink: 0;
}

.login-form :deep(.base-btn) {
  min-height: 42px;
  margin-top: 4px;
  font-size: 14px;
  font-weight: 500;
}
</style>
