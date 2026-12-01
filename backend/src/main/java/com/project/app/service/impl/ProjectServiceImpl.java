package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {

    private final CurrentUserProvider currentUserProvider;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectMapper projectMapper;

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
