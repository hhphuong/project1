package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final ProjectMapper projectMapper;

    @Override
    public ProjectListResponse getProjects(String keyword, Boolean isActive, Integer page, Integer size) {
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

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        // STAFF chỉ thấy dự án mình tham gia; MANAGER thấy toàn bộ (null = không lọc theo thành viên).
        Long memberUserId = currentUser.isManager() ? null : currentUser.userId();

        Pageable pageable = PageRequest.of(
                resolvedPage - 1, resolvedSize, Sort.by(Sort.Direction.ASC, "projectCode"));
        Page<Project> projectPage =
                projectRepository.searchProjects(memberUserId, likeKeyword, isActive, pageable);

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
        return projectMapper.toDetailResponse(project, members, currentUser.isManager());
    }
}
