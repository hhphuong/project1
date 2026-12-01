<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import BaseButton from '@/components/common/BaseButton.vue';
import BasePagination from '@/components/common/BasePagination.vue';
import AddMemberModal from '@/components/project/AddMemberModal.vue';
import CreateProjectModal from '@/components/project/CreateProjectModal.vue';
import ProjectCard from '@/components/project/ProjectCard.vue';
import ProjectDetailModal from '@/components/project/ProjectDetailModal.vue';
import ProjectSearchCombobox from '@/components/project/ProjectSearchCombobox.vue';
import { useNotification } from '@/composables/useNotification';
import { PROJECT_KEYWORD_MAX_LENGTH, useProjectStore } from '@/stores/projectStore';
import { ApiClientError } from '@/types/api';
import type { ProjectSummary } from '@/types/project';

/**
 * SCR-04: Danh sách Dự án (プロジェクト一覧).
 * STAFF: dự án mình tham gia; MANAGER: toàn bộ dự án + nút `+ 新規プロジェクト`.
 */

const projectStore = useProjectStore();
const {
  projects,
  pagination,
  canCreateProject,
  loading,
  error,
  keyword,
  selectedProject,
  isFiltered,
} = storeToRefs(projectStore);
const { notifyError, notifySuccess } = useNotification();

/** Giá trị đang gõ trong ô tìm kiếm (chỉ áp dụng vào lưới khi Enter / 🔍). */
const searchInput = ref<string>('');

const detailOpen = ref<boolean>(false);
const selectedProjectId = ref<number | null>(null);
const detailModalRef = ref<InstanceType<typeof ProjectDetailModal> | null>(null);

/** POP-04: thêm mới dự án (chỉ MANAGER). */
const createOpen = ref<boolean>(false);

/** POP-03: mở đè trên POP-02. */
const addMemberOpen = ref<boolean>(false);
const addMemberProjectId = ref<number | null>(null);

const hasData = computed<boolean>(() => projects.value.length > 0);
const showEmpty = computed<boolean>(() => !loading.value && !error.value && !hasData.value);

function handleApiError(err: unknown): void {
  // 401 đã được axiosClient xử lý (xóa token + chuyển về /login).
  if (err instanceof ApiClientError && err.status === 401) {
    return;
  }
  if (err instanceof ApiClientError && err.errorCode === 'VALIDATION_ERROR') {
    notifyError('検索条件が正しくありません。');
    return;
  }
  notifyError('プロジェクト一覧の取得に失敗しました。');
}

async function runSafely(action: () => Promise<void>): Promise<void> {
  try {
    await action();
  } catch (err) {
    handleApiError(err);
  }
}

/** Enter (không chọn gợi ý) hoặc 🔍 -> lọc lưới card theo từ khóa, về trang 1. */
function handleSearch(rawKeyword: string): void {
  const trimmed = rawKeyword.trim();
  if (trimmed === keyword.value && !selectedProject.value && !error.value) {
    return;
  }
  void runSafely(() => projectStore.search(trimmed));
}

/**
 * Chọn 1 gợi ý trong combobox -> lưới chỉ hiện card của dự án đó.
 * Muốn xem chi tiết thì bấm vào card / `詳細を見る →` (mở POP-02).
 */
function handleSelectSuggestion(project: ProjectSummary): void {
  searchInput.value = project.projectName;
  projectStore.selectProject(project);
}

/** Nút × hoặc xóa hết chữ -> bỏ lọc (store chỉ gọi lại API nếu lưới đang bị thu hẹp). */
function handleClearSearch(): void {
  searchInput.value = '';
  void runSafely(() => projectStore.clearSearch());
}

function handleChangePage(newPage: number): void {
  void runSafely(() => projectStore.changePage(newPage));
}

function handleReload(): void {
  void runSafely(() => projectStore.fetchProjects());
}

function handleOpenDetail(projectId: number): void {
  selectedProjectId.value = projectId;
  detailOpen.value = true;
}

function handleCloseDetail(): void {
  handleCloseAddMember();
  detailOpen.value = false;
  selectedProjectId.value = null;
}

function handleCreateProject(): void {
  createOpen.value = true;
}

function handleCloseCreate(): void {
  createOpen.value = false;
}

/**
 * POP-04 tạo thành công -> đóng popup, thông báo và tải lại SCR-04 (API-12).
 * Đang chọn 1 card từ gợi ý -> bỏ chọn để hiện lại lưới (giữ keyword đang áp dụng).
 */
function handleProjectCreated(): void {
  createOpen.value = false;
  notifySuccess('プロジェクトを追加しました。');
  if (selectedProject.value) {
    searchInput.value = keyword.value;
    void runSafely(() => projectStore.search(keyword.value));
    return;
  }
  void runSafely(() => projectStore.fetchProjects());
}

function handleAddMember(projectId: number): void {
  addMemberProjectId.value = projectId;
  addMemberOpen.value = true;
}

function handleCloseAddMember(): void {
  addMemberOpen.value = false;
  addMemberProjectId.value = null;
}

/** POP-03 thêm thành công -> đóng POP-03, cập nhật POP-02 (API-13) và card SCR-04 (API-12). */
function handleMemberAdded(): void {
  handleCloseAddMember();
  notifySuccess('メンバーを追加しました。');
  void detailModalRef.value?.reload();
  refreshProjectCards();
}

/** API-17 gỡ thành viên thành công (POP-02 tự reload) -> cập nhật card SCR-04. */
function handleMemberRemoved(): void {
  refreshProjectCards();
}

/** Lưới đang hiện 1 card chọn từ gợi ý -> làm mới đúng card đó; ngược lại tải lại trang hiện tại. */
function refreshProjectCards(): void {
  void runSafely(() =>
    selectedProject.value ? projectStore.refreshSelectedProject() : projectStore.fetchProjects(),
  );
}

onMounted(() => {
  searchInput.value = '';
  void runSafely(() => projectStore.initialize());
});
</script>

<template>
  <section class="project-page">
    <header class="page-header">
      <h1 class="page-title">プロジェクト</h1>

      <BaseButton
        v-if="canCreateProject"
        class="create-btn"
        variant="primary"
        @click="handleCreateProject"
      >
        <span aria-hidden="true">＋</span>
        <span>新規プロジェクト</span>
      </BaseButton>
    </header>

    <div class="filter-bar">
      <ProjectSearchCombobox
        v-model="searchInput"
        :max-length="PROJECT_KEYWORD_MAX_LENGTH"
        @search="handleSearch"
        @select="handleSelectSuggestion"
        @clear="handleClearSearch"
      />
    </div>

    <div v-if="loading && !hasData" class="state-box" role="status" aria-live="polite">
      <span class="spinner" aria-hidden="true" />
      <span>読み込み中です...</span>
    </div>

    <div v-else-if="error && !hasData" class="state-box state-box--error">
      <p class="state-box__text">プロジェクト一覧の取得に失敗しました。</p>
      <BaseButton variant="secondary" @click="handleReload">再読み込み</BaseButton>
    </div>

    <div v-else-if="showEmpty" class="state-box">
      <p class="state-box__text">該当するプロジェクトがありません</p>
      <BaseButton v-if="isFiltered" variant="secondary" @click="handleClearSearch">
        検索条件をクリア
      </BaseButton>
    </div>

    <template v-else>
      <div :class="['project-grid', { 'project-grid--loading': loading }]" :aria-busy="loading">
        <ProjectCard
          v-for="project in projects"
          :key="project.projectId"
          :project="project"
          @open="handleOpenDetail"
        />
      </div>

      <BasePagination
        :page="pagination.page"
        :total-pages="pagination.totalPages"
        :disabled="loading"
        @update:page="handleChangePage"
      />
    </template>

    <ProjectDetailModal
      ref="detailModalRef"
      :open="detailOpen"
      :project-id="selectedProjectId"
      :suspend-escape="addMemberOpen"
      @close="handleCloseDetail"
      @add-member="handleAddMember"
      @member-removed="handleMemberRemoved"
    />

    <CreateProjectModal
      v-if="canCreateProject"
      :open="createOpen"
      @close="handleCloseCreate"
      @created="handleProjectCreated"
    />

    <AddMemberModal
      :open="addMemberOpen"
      :project-id="addMemberProjectId"
      @close="handleCloseAddMember"
      @added="handleMemberAdded"
    />
  </section>
</template>

<style scoped>
.project-page {
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

/* Header */
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 16px;
}

/* Ô tìm kiếm nằm dưới tiêu đề */
.filter-bar {
  display: flex;
  align-items: center;
  margin-bottom: 24px;
}

.page-title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  color: var(--color-deep-ocean);
}

.page-header .create-btn {
  padding: 9px 16px;
  border-radius: 8px;
  background-color: var(--color-brand-primary);
  font-weight: 500;
}

.page-header .create-btn:hover:not(:disabled) {
  background-color: var(--color-brand-primary-hover);
}

/* Grid 3 x 2 */
.project-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
  transition: opacity 0.15s ease;
}

.project-grid--loading {
  opacity: 0.6;
  pointer-events: none;
}

.project-page :deep(.pagination) {
  margin-top: auto;
  padding-top: 32px;
}

/* States */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  min-height: 260px;
  padding: 32px 16px;
  border: 1px dashed var(--color-ams-border);
  border-radius: var(--radius-lg);
  background-color: #ffffff;
  color: var(--color-text-muted);
  font-size: 14px;
  text-align: center;
}

.state-box--error {
  color: var(--color-danger);
}

.state-box__text {
  margin: 0;
}

.spinner {
  width: 24px;
  height: 24px;
  border: 2px solid var(--color-ams-border);
  border-top-color: var(--color-brand-primary);
  border-radius: 999px;
  animation: spin 0.75s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 1024px) {
  .project-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .project-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
