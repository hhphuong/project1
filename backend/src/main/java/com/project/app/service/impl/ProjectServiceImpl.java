package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.common.response.PageMeta;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.ProjectMemberPreviewResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.User;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {

    private final CurrentUserProvider currentUserProvider;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final ProjectMapper projectMapper;

    @Override
    public ProjectListResponse getMyProjects(Boolean isActive, Integer page, Integer size) {
        int resolvedPage = (page == null) ? 1 : page;
        int resolvedSize = (size == null) ? 10 : size;
        if (resolvedPage < 1 || resolvedSize < 1) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "page and size must be greater than or equal to 1");
        }

        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        boolean activeOnly = (isActive == null) || isActive;

        List<ProjectMember> memberships = projectMemberRepository
                .findByIdUserIdAndDeletedAtIsNull(currentUser.userId());
        if (memberships.isEmpty()) {
            return ProjectListResponse.builder()
                    .canCreateProject(currentUser.isManager())
                    .projects(List.of())
                    .pagination(PageMeta.builder()
                            .page(resolvedPage)
                            .size(resolvedSize)
                            .totalElements(0)
                            .totalPages(0)
                            .build())
                    .build();
        }

        Map<Long, Boolean> managerFlagByProject = memberships.stream()
                .collect(Collectors.toMap(
                        pm -> pm.getId().getProjectId(),
                        pm -> Boolean.TRUE.equals(pm.getIsManager()),
                        (a, b) -> a || b));

        Set<Long> projectIds = managerFlagByProject.keySet();
        List<Project> projects = activeOnly
                ? projectRepository.findByProjectIdInAndIsActiveTrueAndDeletedAtIsNullOrderByProjectCodeAsc(projectIds)
                : projectRepository.findByProjectIdInAndDeletedAtIsNullOrderByProjectCodeAsc(projectIds);

        int totalElements = projects.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / resolvedSize);
        int fromIndex = (resolvedPage - 1) * resolvedSize;
        List<Project> pagedProjects = fromIndex >= totalElements
                ? List.of()
                : projects.subList(fromIndex, Math.min(fromIndex + resolvedSize, totalElements));

        List<Long> pagedProjectIds = pagedProjects.stream().map(Project::getProjectId).toList();
        List<ProjectMember> allMembers = pagedProjectIds.isEmpty()
                ? List.of()
                : projectMemberRepository.findByIdProjectIdInAndDeletedAtIsNull(pagedProjectIds);

        Map<Long, List<ProjectMember>> membersByProject = allMembers.stream()
                .collect(Collectors.groupingBy(pm -> pm.getId().getProjectId()));

        Set<Long> memberUserIds = allMembers.stream()
                .map(pm -> pm.getId().getUserId())
                .collect(Collectors.toSet());
        Map<Long, User> userById = memberUserIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(memberUserIds).stream()
                .filter(u -> !u.isDeleted())
                .collect(Collectors.toMap(User::getUserId, u -> u));

        List<ProjectSummaryResponse> items = new ArrayList<>(pagedProjects.size());
        for (Project project : pagedProjects) {
            List<ProjectMember> projMembers = membersByProject.getOrDefault(project.getProjectId(), List.of());
            List<ProjectMemberPreviewResponse> previews = projMembers.stream()
                    .map(pm -> userById.get(pm.getId().getUserId()))
                    .filter(u -> u != null)
                    .limit(4)
                    .map(u -> ProjectMemberPreviewResponse.builder()
                            .userId(u.getUserId())
                            .fullname(u.getFullname())
                            .build())
                    .toList();

            items.add(ProjectSummaryResponse.builder()
                    .projectId(project.getProjectId())
                    .projectCode(project.getProjectCode())
                    .projectName(project.getProjectName())
                    .active(Boolean.TRUE.equals(project.getIsActive()))
                    .manager(Boolean.TRUE.equals(managerFlagByProject.get(project.getProjectId())))
                    .memberCount(projMembers.size())
                    .memberPreviews(previews)
                    .build());
        }

        return ProjectListResponse.builder()
                .canCreateProject(currentUser.isManager())
                .projects(items)
                .pagination(PageMeta.builder()
                        .page(resolvedPage)
                        .size(resolvedSize)
                        .totalElements(totalElements)
                        .totalPages(totalPages)
                        .build())
                .build();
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