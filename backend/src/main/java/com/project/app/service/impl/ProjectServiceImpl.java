package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.request.AddProjectMembersRequest;
import com.project.app.dto.request.CreateProjectRequest;
import com.project.app.dto.request.UpdateProjectRequest;
import com.project.app.dto.request.UpdateProjectStatusRequest;
import com.project.app.dto.response.AddProjectMembersResponse;
import com.project.app.dto.response.CreateProjectResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
import com.project.app.dto.response.RemoveProjectMemberResponse;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {

    static final int DEFAULT_PAGE_SIZE = 10;
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_KEYWORD_LENGTH = 100;

    private final CurrentUserProvider currentUserProvider;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final DailyLogDetailRepository dailyLogDetailRepository;
    private final ProjectMapper projectMapper;

    @Override
    public ProjectListResponse getProjects(
            String keyword, Boolean isActive, Boolean memberOnly, Boolean managedOnly,
            String sort, Integer page, Integer size) {
        int resolvedPage = (page == null) ? 1 : page;
        int resolvedSize = (size == null) ? DEFAULT_PAGE_SIZE : size;
        if (resolvedPage < 1 || resolvedSize < 1 || resolvedSize > MAX_PAGE_SIZE) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "page must be >= 1 and size must be between 1 and " + MAX_PAGE_SIZE);
        }

        String trimmedKeyword = (keyword == null) ? "" : keyword.trim();
        if (trimmedKeyword.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "keyword must be at most " + MAX_KEYWORD_LENGTH + " characters");
        }
        String likeKeyword = trimmedKeyword.isEmpty() ? null : escapeLike(trimmedKeyword);
        Sort resolvedSort = resolveSort(sort);

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        // STAFF chỉ thấy dự án mình tham gia; MANAGER thấy toàn bộ (null = không lọc theo thành viên),
        // trừ khi memberOnly = true (VD: dropdown chấm công theo BR-16).
        boolean filterByMember = !currentUser.isManager() || Boolean.TRUE.equals(memberOnly);
        Long memberUserId = filterByMember ? currentUser.userId() : null;
        // Bộ lọc `管理中` (SCR-04): chỉ dự án currentUser là manager active.
        boolean filterByManager = Boolean.TRUE.equals(managedOnly);
        Long managerUserId = filterByManager ? currentUser.userId() : null;

        Pageable pageable = PageRequest.of(resolvedPage - 1, resolvedSize, resolvedSort);
        // Manager của dự án luôn là MANAGER -> STAFF lọc `管理中` luôn rỗng (không cần truy vấn).
        Page<Project> projectPage = (filterByManager && !currentUser.isManager())
                ? Page.empty(pageable)
                : projectRepository.searchProjects(
                        memberUserId, managerUserId, likeKeyword, isActive, pageable);

        List<Project> projects = projectPage.getContent();
        Map<Long, List<ProjectMember>> membersByProject = projects.isEmpty()
                ? Map.of()
                : projectMemberRepository
                        .findActiveMembersWithUserByProjectIds(
                                projects.stream().map(Project::getProjectId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(
                                member -> member.getId().getProjectId(),
                                LinkedHashMap::new,
                                Collectors.toList()));

        List<ProjectSummaryResponse> items = projects.stream()
                .map(project -> projectMapper.toSummaryResponse(
                        project,
                        membersByProject.getOrDefault(project.getProjectId(), List.of()),
                        currentUser.userId()))
                .toList();

        PageMeta pagination = PageMeta.builder()
                .page(resolvedPage)
                .size(resolvedSize)
                .totalElements(projectPage.getTotalElements())
                .totalPages(projectPage.getTotalPages())
                .build();

        return ProjectListResponse.builder()
                .canCreateProject(currentUser.isManager())
                .projects(items)
                .pagination(pagination)
                .build();
    }

    static final String SORT_CODE = "CODE";
    static final String SORT_NEWEST = "NEWEST";

    /**
     * API-12 `sort`: CODE (mặc định, projectCode ASC) | NEWEST (dự án mới thêm trước — SCR-04).
     * NEWEST: created_at DESC, project_id DESC (dữ liệu nhập tay có thể trùng created_at).
     */
    static Sort resolveSort(String sort) {
        String value = (sort == null) ? "" : sort.trim();
        if (value.isEmpty() || SORT_CODE.equalsIgnoreCase(value)) {
            return Sort.by(Sort.Direction.ASC, "projectCode");
        }
        if (SORT_NEWEST.equalsIgnoreCase(value)) {
            return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("projectId"));
        }
        throw new BusinessException(
                HttpStatus.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "sort must be one of " + SORT_CODE + ", " + SORT_NEWEST);
    }

    /** Escape ký tự đặc biệt của LIKE bằng ký tự escape `!` (khớp `ESCAPE '!'` trong ProjectRepository). */
    static String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    @Override
    public ProjectDetailResponse getProjectDetail(Long projectId) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();

        Project project = projectRepository.findByProjectIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "projectId", projectId));

        // STAFF chỉ được xem dự án mình đang tham gia; MANAGER xem được mọi dự án.
        if (!currentUser.isManager()
                && !projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(
                        projectId, currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "You do not have permission to view this project");
        }

        List<ProjectMember> members = projectMemberRepository.findActiveMembersWithUser(projectId);

        // API-18 / API-19: chỉ MANAGER đồng thời là manager active của dự án (danh sách members đã chỉ gồm active).
        boolean canManageProject = currentUser.isManager() && members.stream()
                .anyMatch(member -> member.getId() != null
                        && currentUser.userId().equals(member.getId().getUserId())
                        && Boolean.TRUE.equals(member.getIsManager()));
        // Chỉ query giờ công khi thật sự cần (người có quyền quản lý & dự án đang hoạt động).
        boolean canEditProjectCode = canManageProject
                && Boolean.TRUE.equals(project.getIsActive())
                && !dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(projectId);

        return projectMapper.toDetailResponse(
                // Thêm / gỡ thành viên cũng chỉ dành cho manager của dự án -> canAddMember = canManageProject.
                project, members, canManageProject, canManageProject, canEditProjectCode);
    }

    @Override
    @Transactional
    public CreateProjectResponse updateProject(Long projectId, UpdateProjectRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Project project = requireManageableProject(projectId, currentUser, "Only the project manager can edit this project");

        if (!Boolean.TRUE.equals(project.getIsActive())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "終了したプロジェクトは編集できません。再開してから編集してください");
        }

        String projectName = requireTrimmed(
                request.getProjectName(), "projectName", "プロジェクト名",
                CreateProjectRequest.PROJECT_NAME_MAX_LENGTH);
        String projectCode = requireTrimmed(
                request.getProjectCode(), "projectCode", "プロジェクトコード",
                CreateProjectRequest.PROJECT_CODE_MAX_LENGTH);

        // So sánh chính xác từng ký tự: đổi hoa/thường cũng tính là đổi mã.
        if (!projectCode.equals(project.getProjectCode())) {
            if (dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(projectId)) {
                String message = "工数登録済みのためコードは変更できません";
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message,
                        Map.of("projectCode", message));
            }
            if (projectRepository.existsByProjectCodeAndProjectIdNot(projectCode, projectId)) {
                throw duplicateProjectCodeException();
            }
        }

        project.setProjectName(projectName);
        project.setProjectCode(projectCode);
        Project saved;
        try {
            saved = projectRepository.saveAndFlush(project);
        } catch (DataIntegrityViolationException ex) {
            // Request khác vừa dùng cùng project_code -> vi phạm UNIQUE.
            throw duplicateProjectCodeException();
        }
        return projectMapper.toCreateResponse(saved);
    }

    @Override
    @Transactional
    public CreateProjectResponse updateProjectStatus(Long projectId, UpdateProjectStatusRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Project project = requireManageableProject(
                projectId, currentUser, "Only the project manager can change the project status");

        boolean targetActive = Boolean.TRUE.equals(request.getIsActive());
        if (targetActive == Boolean.TRUE.equals(project.getIsActive())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    targetActive ? "このプロジェクトは既に稼働中です" : "このプロジェクトは既に終了しています");
        }

        project.setIsActive(targetActive);
        return projectMapper.toCreateResponse(projectRepository.save(project));
    }

    /**
     * API-16 ~ API-19 (quản lý dự án): role MANAGER (403) -> dự án tồn tại, chưa xóa mềm (404)
     * -> currentUser là manager active của dự án (403).
     */
    private Project requireManageableProject(Long projectId, CurrentUser currentUser, String forbiddenMessage) {
        if (!currentUser.isManager()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN_ACCESS, forbiddenMessage);
        }

        Project project = projectRepository.findByProjectIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "projectId", projectId));

        if (!isActiveProjectManager(projectMemberRepository, projectId, currentUser.userId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN_ACCESS, forbiddenMessage);
        }
        return project;
    }

    /**
     * userId có phải manager active của dự án không (project_members.is_manager = true, deleted_at IS NULL).
     * Dùng chung với UserServiceImpl (API-15).
     */
    static boolean isActiveProjectManager(
            ProjectMemberRepository projectMemberRepository, Long projectId, Long userId) {
        return projectMemberRepository
                .findById(new ProjectMemberId(projectId, userId))
                .filter(member -> member.getDeletedAt() == null && Boolean.TRUE.equals(member.getIsManager()))
                .isPresent();
    }

    @Override
    @Transactional
    public CreateProjectResponse createProject(CreateProjectRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        if (!currentUser.isManager()) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "Only MANAGER can create projects");
        }

        String projectName = requireTrimmed(
                request.getProjectName(), "projectName", "プロジェクト名",
                CreateProjectRequest.PROJECT_NAME_MAX_LENGTH);
        String projectCode = requireTrimmed(
                request.getProjectCode(), "projectCode", "プロジェクトコード",
                CreateProjectRequest.PROJECT_CODE_MAX_LENGTH);

        // memberIds (tùy chọn theo contract; POP-04 không gửi): không trùng, phải tồn tại, bỏ qua chính người tạo.
        List<Long> extraMemberIds = new ArrayList<>();
        if (request.getMemberIds() != null) {
            Set<Long> seen = new HashSet<>();
            for (Long userId : request.getMemberIds()) {
                if (userId == null || !seen.add(userId)) {
                    throw new BusinessException(
                            HttpStatus.BAD_REQUEST,
                            ErrorCode.VALIDATION_ERROR,
                            "同じ社員が重複して指定されています",
                            Map.of("memberIds", "同じ社員が重複して指定されています"));
                }
            }
            for (Long userId : seen) {
                userRepository.findByUserIdAndDeletedAtIsNull(userId)
                        .orElseThrow(() -> new ResourceNotFoundException("User", "userId", userId));
                if (!userId.equals(currentUser.userId())) {
                    extraMemberIds.add(userId);
                }
            }
        }

        if (projectRepository.existsByProjectCode(projectCode)) {
            throw duplicateProjectCodeException();
        }

        Project saved;
        try {
            saved = projectRepository.saveAndFlush(Project.builder()
                    .projectName(projectName)
                    .projectCode(projectCode)
                    .isActive(true)
                    .build());
        } catch (DataIntegrityViolationException ex) {
            // Request khác vừa tạo cùng project_code -> vi phạm UNIQUE.
            throw duplicateProjectCodeException();
        }

        Long projectId = saved.getProjectId();
        List<ProjectMember> members = new ArrayList<>();
        members.add(ProjectMember.builder()
                .id(new ProjectMemberId(projectId, currentUser.userId()))
                .isManager(true)
                .build());
        for (Long userId : extraMemberIds) {
            members.add(ProjectMember.builder()
                    .id(new ProjectMemberId(projectId, userId))
                    .isManager(false)
                    .build());
        }
        projectMemberRepository.saveAll(members);

        return projectMapper.toCreateResponse(saved);
    }

    /** Trim và kiểm tra bắt buộc / độ dài; lỗi trả VALIDATION_ERROR kèm map theo field cho FE. */
    private static String requireTrimmed(String value, String field, String label, int maxLength) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            String message = label + "を入力してください";
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message, Map.of(field, message));
        }
        if (trimmed.length() > maxLength) {
            String message = label + "は" + maxLength + "文字以内で入力してください";
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message, Map.of(field, message));
        }
        return trimmed;
    }

    private BusinessException duplicateProjectCodeException() {
        String message = "このプロジェクトコードは既に使用されています";
        return new BusinessException(
                HttpStatus.CONFLICT,
                ErrorCode.DUPLICATE_PROJECT_CODE,
                message,
                Map.of("projectCode", message));
    }

    @Override
    @Transactional
    public AddProjectMembersResponse addMembers(Long projectId, AddProjectMembersRequest request) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        Project project = requireManageableProject(
                projectId, currentUser, "Only the project manager can add project members");

        if (!Boolean.TRUE.equals(project.getIsActive())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "終了したプロジェクトにはメンバーを追加できません");
        }

        List<AddProjectMembersRequest.MemberItem> items = request.getMembers();
        Set<Long> seenUserIds = new HashSet<>();
        for (AddProjectMembersRequest.MemberItem item : items) {
            // Manager của dự án luôn là người tạo (API-14); không có chức năng chỉ định thêm manager.
            if (Boolean.TRUE.equals(item.getIsManager())) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "メンバーはマネージャーとして追加できません");
            }
            if (!seenUserIds.add(item.getUserId())) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        ErrorCode.VALIDATION_ERROR,
                        "同じ社員が重複して指定されています");
            }
        }

        // Nhân viên phải tồn tại và chưa bị xóa mềm.
        for (AddProjectMembersRequest.MemberItem item : items) {
            userRepository.findByUserIdAndDeletedAtIsNull(item.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "userId", item.getUserId()));
        }

        List<ProjectMember> toSave = new ArrayList<>();
        List<Long> duplicatedUserIds = new ArrayList<>();
        for (AddProjectMembersRequest.MemberItem item : items) {
            ProjectMemberId memberId = new ProjectMemberId(projectId, item.getUserId());
            // findById không lọc deleted_at -> thấy được cả bản ghi đã xóa mềm để khôi phục.
            Optional<ProjectMember> existing = projectMemberRepository.findById(memberId);

            if (existing.isEmpty()) {
                toSave.add(ProjectMember.builder().id(memberId).isManager(false).build());
            } else if (existing.get().getDeletedAt() == null) {
                duplicatedUserIds.add(item.getUserId());
            } else {
                ProjectMember restored = existing.get();
                restored.setDeletedAt(null);
                restored.setIsManager(false);
                toSave.add(restored);
            }
        }

        if (!duplicatedUserIds.isEmpty()) {
            throw duplicateMemberException(duplicatedUserIds);
        }

        try {
            projectMemberRepository.saveAllAndFlush(toSave);
        } catch (DataIntegrityViolationException ex) {
            // Request khác vừa thêm cùng (project_id, user_id) -> trùng PK.
            throw duplicateMemberException(items.stream()
                    .map(AddProjectMembersRequest.MemberItem::getUserId)
                    .toList());
        }

        return AddProjectMembersResponse.builder()
                .projectId(projectId)
                .addedCount(toSave.size())
                .build();
    }

    @Override
    @Transactional
    public RemoveProjectMemberResponse removeMember(Long projectId, Long userId) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        requireManageableProject(projectId, currentUser, "Only the project manager can remove project members");

        if (userId.equals(currentUser.userId())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "自分自身をプロジェクトから外すことはできません");
        }

        ProjectMember member = projectMemberRepository.findById(new ProjectMemberId(projectId, userId))
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectMember", "userId", userId));

        // Không gỡ manager -> dự án luôn còn ít nhất 1 manager.
        if (Boolean.TRUE.equals(member.getIsManager())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "マネージャーはプロジェクトから外せません");
        }

        member.softDelete();
        projectMemberRepository.save(member);

        return RemoveProjectMemberResponse.builder()
                .projectId(projectId)
                .userId(userId)
                .build();
    }

    private BusinessException duplicateMemberException(List<Long> userIds) {
        return new BusinessException(
                HttpStatus.CONFLICT,
                ErrorCode.DUPLICATE_PROJECT_MEMBER,
                "この社員は既にプロジェクトのメンバーです",
                Map.of("userIds", userIds));
    }
}
