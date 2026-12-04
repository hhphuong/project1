import { computed, ref } from 'vue';
import { acceptHMRUpdate, defineStore } from 'pinia';
import { projectApi } from '@/api/projectApi';
import type { PaginationMeta } from '@/types/api';
import type { CreateProjectResponse, ProjectListResponse, ProjectSummary } from '@/types/project';

/** SCR-04: lưới 3 cột x 2 hàng. */
export const PROJECT_PAGE_SIZE = 6;
export const PROJECT_KEYWORD_MAX_LENGTH = 100;

/** Bộ lọc phạm vi của MANAGER trên SCR-04: `すべて` (all) / `管理中` (managed). */
export type ProjectScope = 'all' | 'managed';

/** Bộ lọc trạng thái trên SCR-04 (STAFF & MANAGER): `すべて` / `稼働中` / `終了`. */
export type ProjectStatusFilter = 'all' | 'active' | 'ended';

/** Đổi bộ lọc `状態` sang tham số `isActive` của API-12 (`すべて` = không gửi). */
export function statusToIsActive(status: ProjectStatusFilter): boolean | undefined {
  if (status === 'active') return true;
  if (status === 'ended') return false;
  return undefined;
}

export const useProjectStore = defineStore('project', () => {
  /** Từ khóa đã áp dụng (đã trim) — giữ nguyên khi chuyển trang. */
  const keyword = ref<string>('');
  /** Phạm vi đang chọn; mặc định `すべて`. */
  const scope = ref<ProjectScope>('all');
  /** Trạng thái đang chọn; mặc định `すべて`. Kết hợp AND với keyword và phạm vi. */
  const status = ref<ProjectStatusFilter>('all');
  const page = ref<number>(1);
  const size = ref<number>(PROJECT_PAGE_SIZE);

  const listData = ref<ProjectListResponse | null>(null);
  const loading = ref<boolean>(false);
  const error = ref<string | null>(null);
  /** Dự án được chọn từ gợi ý combobox -> lưới chỉ hiện đúng 1 card này (null = hiện theo API-12). */
  const selectedProject = ref<ProjectSummary | null>(null);

  let requestSeq = 0;

  const projects = computed<ProjectSummary[]>(() =>
    selectedProject.value ? [selectedProject.value] : (listData.value?.projects ?? []),
  );
  const canCreateProject = computed<boolean>(() => listData.value?.canCreateProject ?? false);
  const pagination = computed<PaginationMeta>(() => {
    if (selectedProject.value) {
      return { page: 1, size: size.value, totalElements: 1, totalPages: 1 };
    }
    return (
      listData.value?.pagination ?? {
        page: page.value,
        size: size.value,
        totalElements: 0,
        totalPages: 0,
      }
    );
  });
  /** Lưới đang bị thu hẹp (theo keyword hoặc theo 1 dự án đã chọn). */
  const isFiltered = computed<boolean>(() => !!keyword.value || selectedProject.value !== null);

  /**
   * Gọi API-12 với keyword/page hiện tại. Chỉ kết quả của request mới nhất được áp dụng
   * (tránh kết quả cũ ghi đè khi người dùng gõ/chuyển trang nhanh). Lỗi được ném lại cho view.
   */
  async function fetchProjects(): Promise<void> {
    const seq = ++requestSeq;
    loading.value = true;
    error.value = null;
    try {
      const result = await projectApi.getProjects({
        keyword: keyword.value || undefined,
        managedOnly: scope.value === 'managed' || undefined,
        isActive: statusToIsActive(status.value),
        // SCR-04: dự án mới thêm đứng trước.
        sort: 'NEWEST',
        page: page.value,
        size: size.value,
      });
      if (seq === requestSeq) {
        listData.value = result;
      }
    } catch (err) {
      if (seq === requestSeq) {
        error.value = err instanceof Error ? err.message : 'プロジェクト一覧の取得に失敗しました';
        throw err;
      }
    } finally {
      if (seq === requestSeq) {
        loading.value = false;
      }
    }
  }

  async function search(rawKeyword: string): Promise<void> {
    selectedProject.value = null;
    keyword.value = rawKeyword.trim().slice(0, PROJECT_KEYWORD_MAX_LENGTH);
    page.value = 1;
    await fetchProjects();
  }

  /** Chọn 1 gợi ý trong combobox -> lưới chỉ hiện card của dự án đó (không gọi thêm API). */
  function selectProject(project: ProjectSummary): void {
    requestSeq += 1; // bỏ qua kết quả của request lọc lưới đang chạy dở (nếu có)
    loading.value = false;
    error.value = null;
    selectedProject.value = project;
  }

  /**
   * Làm mới card của dự án đang được chọn từ gợi ý (VD: sau khi POP-03 thêm thành viên).
   * `selectedProject` là bản lưu lúc gõ tìm kiếm nên phải lấy lại từ API-12 (tìm theo tên, khớp projectId).
   */
  async function refreshSelectedProject(): Promise<void> {
    const current = selectedProject.value;
    if (!current) {
      return;
    }
    const result = await projectApi.getProjects({
      keyword: current.projectName.trim().slice(0, PROJECT_KEYWORD_MAX_LENGTH),
      page: 1,
      size: 100,
    });
    const fresh = result.projects.find((project) => project.projectId === current.projectId);
    // Chỉ cập nhật nếu người dùng vẫn đang chọn đúng dự án này.
    if (fresh && selectedProject.value?.projectId === current.projectId) {
      selectedProject.value = fresh;
    }
  }

  /**
   * API-18 / API-19: cập nhật card đang được chọn từ gợi ý bằng dữ liệu mới (tên / mã / trạng thái).
   * Không gọi lại API-12 vì `refreshSelectedProject()` tìm theo tên — sau khi đổi tên sẽ không khớp.
   */
  function applyProjectUpdate(updated: CreateProjectResponse): void {
    const current = selectedProject.value;
    if (!current || current.projectId !== updated.projectId) {
      return;
    }
    selectedProject.value = {
      ...current,
      projectCode: updated.projectCode,
      projectName: updated.projectName,
      isActive: updated.isActive,
    };
  }

  async function changePage(newPage: number): Promise<void> {
    if (selectedProject.value) {
      return;
    }
    const totalPages = pagination.value.totalPages;
    if (newPage < 1 || (totalPages > 0 && newPage > totalPages) || newPage === page.value) {
      return;
    }
    page.value = newPage;
    await fetchProjects();
  }

  /** Bỏ mọi bộ lọc; chỉ gọi lại API khi lưới thật sự đang bị thu hẹp hoặc đang lỗi. */
  async function clearSearch(): Promise<void> {
    if (!isFiltered.value && !error.value && listData.value) {
      return;
    }
    await search('');
  }

  /**
   * Đổi bộ lọc `すべて / 管理中`: bỏ card đang chọn từ gợi ý, giữ nguyên keyword, về trang 1.
   */
  async function changeScope(newScope: ProjectScope): Promise<void> {
    if (newScope === scope.value) {
      return;
    }
    scope.value = newScope;
    selectedProject.value = null;
    page.value = 1;
    await fetchProjects();
  }

  /**
   * Đổi bộ lọc `すべて / 稼働中 / 終了`: bỏ card đang chọn từ gợi ý, giữ nguyên keyword và phạm vi,
   * về trang 1.
   */
  async function changeStatus(newStatus: ProjectStatusFilter): Promise<void> {
    if (newStatus === status.value) {
      return;
    }
    status.value = newStatus;
    selectedProject.value = null;
    page.value = 1;
    await fetchProjects();
  }

  /** Mở màn hình: luôn bắt đầu lại từ trang 1, không lọc, phạm vi `すべて`, trạng thái `すべて`. */
  async function initialize(): Promise<void> {
    selectedProject.value = null;
    keyword.value = '';
    scope.value = 'all';
    status.value = 'all';
    page.value = 1;
    listData.value = null;
    await fetchProjects();
  }

  return {
    keyword,
    scope,
    status,
    page,
    size,
    listData,
    loading,
    error,
    selectedProject,
    projects,
    canCreateProject,
    pagination,
    isFiltered,
    fetchProjects,
    search,
    selectProject,
    refreshSelectedProject,
    applyProjectUpdate,
    changePage,
    changeScope,
    changeStatus,
    clearSearch,
    initialize,
  };
});

// Dev (Vite HMR): sửa store thì cập nhật luôn instance đang chạy, không cần tải lại trang.
if (import.meta.hot) {
  import.meta.hot.accept(acceptHMRUpdate(useProjectStore, import.meta.hot));
}
