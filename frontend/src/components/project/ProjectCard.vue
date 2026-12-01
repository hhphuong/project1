<script setup lang="ts">
import { computed } from 'vue';
import type { ProjectSummary } from '@/types/project';

/**
 * SCR-04: thẻ dự án trong lưới danh sách.
 * Bấm vào thẻ hoặc `詳細を見る →` -> emit `open` để màn cha mở POP-02.
 */
interface Props {
  project: ProjectSummary;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  (e: 'open', projectId: number): void;
}>();

const MAX_AVATARS = 3;

/** Bảng màu nền avatar (chọn theo userId để cùng một người luôn cùng màu). */
const AVATAR_TONES = ['tone-blue', 'tone-green', 'tone-amber', 'tone-pink', 'tone-violet', 'tone-slate'];

const avatars = computed(() =>
  props.project.memberPreviews.slice(0, MAX_AVATARS).map((member) => ({
    userId: member.userId,
    fullname: member.fullname,
    initial: Array.from((member.fullname ?? '').trim())[0] ?? '?',
    tone: AVATAR_TONES[Math.abs(member.userId) % AVATAR_TONES.length],
  })),
);

const remainingCount = computed<number>(() =>
  Math.max(props.project.memberCount - MAX_AVATARS, 0),
);

function handleOpen(): void {
  emit('open', props.project.projectId);
}
</script>

<template>
  <article
    :class="['project-card', { 'project-card--inactive': !project.isActive }]"
    @click="handleOpen"
  >
    <div class="project-card__body">
      <div class="project-card__top">
        <span class="project-card__icon" aria-hidden="true">
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path
              d="M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z"
            />
          </svg>
        </span>
        <span v-if="project.isActive" class="badge badge-success">稼働中</span>
        <span v-else class="badge badge-muted">終了</span>
      </div>

      <h3 class="project-card__name" :title="project.projectName">{{ project.projectName }}</h3>

      <span class="project-card__code">
        <span>プロジェクトコード：</span>
        <span class="project-card__code-value">{{ project.projectCode }}</span>
      </span>
    </div>

    <footer class="project-card__footer">
      <div class="project-card__members">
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
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
          <path d="M16 3.13a4 4 0 0 1 0 7.75" />
        </svg>
        <span class="project-card__member-count">メンバー：{{ project.memberCount }}名</span>

        <span v-if="avatars.length > 0" class="avatar-stack">
          <span
            v-for="avatar in avatars"
            :key="avatar.userId"
            :class="['avatar', avatar.tone]"
            :title="avatar.fullname"
          >
            {{ avatar.initial }}
          </span>
          <span
            v-if="remainingCount > 0"
            class="avatar avatar--more"
            :title="`他 ${remainingCount}名`"
          >
            +{{ remainingCount }}
          </span>
        </span>
      </div>

      <button type="button" class="project-card__link" @click.stop="handleOpen">
        詳細を見る →
      </button>
    </footer>
  </article>
</template>

<style scoped>
.project-card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background-color: #ffffff;
  border: 1px solid var(--color-ams-border);
  border-top: 4px solid var(--color-brand-primary);
  border-radius: var(--radius-lg);
  box-shadow: 0 2px 6px rgba(18, 40, 75, 0.1);
  overflow: hidden;
  cursor: pointer;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.project-card:hover {
  box-shadow: var(--shadow-lg);
  transform: translateY(-1px);
}

.project-card--inactive {
  border-top-color: var(--color-disabled);
}

.project-card__body {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  flex: 1;
  padding: 20px;
}

.project-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  align-self: stretch;
}

.project-card__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background-color: #ebf3fa;
  color: var(--color-deep-ocean);
}

.project-card__name {
  margin: 4px 0 0;
  max-width: 100%;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-deep-ocean);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-card__code {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
  padding: 3px 10px;
  border: 1px solid var(--color-ams-border);
  border-radius: 6px;
  background-color: var(--color-ams-surface);
  color: var(--color-ams-text);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.project-card__code-value {
  font-weight: 500;
}

.project-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 12px 20px;
  border-top: 1px solid var(--color-ams-border);
  background-color: var(--color-ams-surface);
}

.project-card__members {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  color: var(--color-ams-text);
  font-size: 12px;
}

.project-card__member-count {
  white-space: nowrap;
}

.avatar-stack {
  display: inline-flex;
  align-items: center;
  margin-left: 4px;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border: 2px solid #ffffff;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.avatar + .avatar {
  margin-left: -6px;
}

.tone-blue {
  background-color: #dbeafe;
  color: #1e40af;
}

.tone-green {
  background-color: #d1fae5;
  color: #047857;
}

.tone-amber {
  background-color: #fef3c7;
  color: #b45309;
}

.tone-pink {
  background-color: #fce7f3;
  color: #be185d;
}

.tone-violet {
  background-color: #ede9fe;
  color: #6d28d9;
}

.tone-slate {
  background-color: #e2e8f0;
  color: #334155;
}

.avatar--more {
  background-color: #f1f5f9;
  color: var(--color-text-muted);
  font-weight: 600;
}

.project-card__link {
  flex-shrink: 0;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-brand-primary);
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.project-card__link:hover {
  text-decoration: underline;
}

.project-card__link:focus-visible {
  outline: 2px solid var(--color-brand-primary);
  outline-offset: 2px;
  border-radius: 2px;
}
</style>
