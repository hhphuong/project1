<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { RouterView, useRoute } from 'vue-router';
import AppHeader from '@/components/common/AppHeader.vue';
import AppSidebar from '@/components/common/AppSidebar.vue';
import { useNotification } from '@/composables/useNotification';

const { notifications, dismiss } = useNotification();
const route = useRoute();

// Route có meta.layout = 'blank' (VD: /login) không hiển thị sidebar/khung chung.
const isBlankLayout = computed(() => route.meta.layout === 'blank');

const isSidebarOpen = ref(false);
let mediaQueryList: MediaQueryList | null = null;

function closeSidebar(): void {
  isSidebarOpen.value = false;
}

function toggleSidebar(): void {
  isSidebarOpen.value = !isSidebarOpen.value;
}

function handleEscapeKey(event: KeyboardEvent): void {
  if (event.key === 'Escape' && isSidebarOpen.value) {
    closeSidebar();
  }
}

function handleMediaChange(event: MediaQueryListEvent): void {
  if (!event.matches) {
    closeSidebar();
  }
}

watch(
  () => route.fullPath,
  () => {
    closeSidebar();
  },
);

onMounted(() => {
  document.addEventListener('keydown', handleEscapeKey);
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    mediaQueryList = window.matchMedia('(max-width: 1024px)');
    mediaQueryList.addEventListener('change', handleMediaChange);
  }
});

onBeforeUnmount(() => {
  document.removeEventListener('keydown', handleEscapeKey);
  if (mediaQueryList) {
    mediaQueryList.removeEventListener('change', handleMediaChange);
  }
});
</script>

<template>
  <div class="app-shell">
    <RouterView v-if="isBlankLayout" />

    <div v-else class="app-layout">
      <div
        v-if="isSidebarOpen"
        class="sidebar-backdrop"
        aria-hidden="true"
        @click="closeSidebar"
      />
      <AppSidebar :open="isSidebarOpen" @close="closeSidebar" />
      <div class="app-content">
        <AppHeader :sidebar-open="isSidebarOpen" @toggle-sidebar="toggleSidebar" />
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
  padding: var(--space-6) var(--space-6) 40px;
  background-color: var(--color-bg);
}

.sidebar-backdrop {
  display: none;
}

@media (max-width: 1024px) {
  .sidebar-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    z-index: var(--z-drawer-backdrop);
    background-color: var(--color-modal-overlay);
  }
}

@media (max-width: 640px) {
  .app-main {
    padding: var(--space-4) var(--space-3) var(--space-8);
  }
}

.toast-container {
  position: fixed;
  right: 20px;
  bottom: 20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  z-index: var(--z-toast);
}

.toast {
  padding: 12px 16px;
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-md);
  font-size: var(--font-size-body);
  font-weight: 500;
  cursor: pointer;
}

.toast--success {
  background-color: var(--color-success-bg);
  color: var(--color-success-text);
  border: 1px solid #bbf7d0;
}

.toast--error {
  background-color: var(--color-danger-bg);
  color: var(--color-danger);
  border: 1px solid #fecaca;
}
</style>
