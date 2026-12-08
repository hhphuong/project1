<script setup lang="ts">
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
      </div>

      <button type="button" class="project-card__link" @click.stop="handleOpen">
        詳細を見る →
      </button>
    </footer>
  </article>
</template>

<style scoped>
/*
 * Kích thước co giãn theo độ rộng màn hình (clamp): giữ nguyên như design ở laptop 1280–1366px,
 * to dần trên màn lớn (tối đa khoảng 2560px) để lưới 3 x 2 không bị trống. Số card / trang không đổi.
 */
.project-card {
  --card-pad-x: clamp(20px, 1.25vw, 28px);
  --card-pad-y: clamp(20px, 1.25vw, 28px);
  --card-footer-pad-y: clamp(12px, 0.6vw + 4px, 16px);
  --card-name-size: clamp(16px, 0.75vw + 6px, 20px);
  --card-text-size: clamp(12px, 0.35vw + 7.5px, 14px);
  --card-icon-size: clamp(36px, 0.6vw + 28px, 44px);
  --card-body-min-height: clamp(148px, 7vw + 60px, 210px);

  display: flex;
  flex-direction: column;
  min-width: 0;
  background-color: var(--color-surface);
  border: 1px solid var(--color-border);
  border-top: 4px solid var(--color-primary);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-md);
  overflow: hidden;
  cursor: pointer;
  transition:
    box-shadow 0.15s ease,
    transform 0.15s ease;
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
  min-height: var(--card-body-min-height);
  padding: var(--card-pad-y) var(--card-pad-x);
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
  width: var(--card-icon-size);
  height: var(--card-icon-size);
  border-radius: var(--radius-md);
  background-color: var(--color-primary-soft);
  color: var(--color-deep-ocean);
}

.project-card__name {
  margin: 4px 0 0;
  max-width: 100%;
  font-size: var(--card-name-size);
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
  font-size: var(--card-text-size);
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
  padding: var(--card-footer-pad-y) var(--card-pad-x);
  border-top: 1px solid var(--color-ams-border);
  background-color: var(--color-ams-surface);
}

.project-card__members {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  color: var(--color-ams-text);
  font-size: var(--card-text-size);
}

.project-card__member-count {
  white-space: nowrap;
}

.project-card__link {
  flex-shrink: 0;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-brand-primary);
  font-family: inherit;
  font-size: var(--card-text-size);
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
