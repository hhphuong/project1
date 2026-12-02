<script setup lang="ts">
import { computed } from 'vue';
import { RouterView, useRoute } from 'vue-router';
import AppHeader from '@/components/common/AppHeader.vue';
import AppSidebar from '@/components/common/AppSidebar.vue';
import { useNotification } from '@/composables/useNotification';

const { notifications, dismiss } = useNotification();
const route = useRoute();

// Route có meta.layout = 'blank' (VD: /login) không hiển thị sidebar/khung chung.
const isBlankLayout = computed(() => route.meta.layout === 'blank');
</script>

<template>
  <div class="app-shell">
    <RouterView v-if="isBlankLayout" />

    <div v-else class="app-layout">
      <AppSidebar />
      <div class="app-content">
        <AppHeader />
        <main class="app-main">
          <RouterView />
        </main>
      </div>
    </div>

    <div v-if="notifications.length > 0" class="toast-container">
      <div
        v-for="item in notifications"
        :key="item.id"
        :class="['toast', `toast--${item.type}`]"
        @click="dismiss(item.id)"
      >
        {{ item.message }}
      </div>
    </div>
  </div>
</template>

<style scoped>
.app-layout {
  display: flex;
  min-height: 100vh;
}

.app-content {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.app-main {
  flex: 1;
  min-width: 0;
  padding: 28px 24px 48px;
  background-color: var(--color-ams-surface);
}

.toast-container {
  position: fixed;
  right: 20px;
  bottom: 20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  z-index: 1000;
}

.toast {
  padding: 12px 16px;
  border-radius: var(--radius-sm);
  box-shadow: var(--shadow-md);
  font-size: 0.9rem;
  font-weight: 500;
  cursor: pointer;
}

.toast--success {
  background-color: var(--color-success-bg);
  color: var(--color-success);
  border: 1px solid #bbf7d0;
}

.toast--error {
  background-color: var(--color-danger-bg);
  color: var(--color-danger);
  border: 1px solid #fecaca;
}
</style>
