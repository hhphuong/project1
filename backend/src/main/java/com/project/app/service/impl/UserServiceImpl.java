package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.SelectableUserListResponse;
import com.project.app.dto.response.SelectableUserResponse;
import com.project.app.mapper.UserMapper;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    static final int MAX_KEYWORD_LENGTH = 100;

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserMapper userMapper;

    @Override
    public SelectableUserListResponse getSelectableUsers(Long excludeProjectId, String keyword) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        if (!currentUser.isManager()) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.FORBIDDEN_ACCESS,
                    "Only MANAGER can search users to add to a project");
        }

        String trimmedKeyword = (keyword == null) ? "" : keyword.trim();
        if (trimmedKeyword.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "keyword must be at most " + MAX_KEYWORD_LENGTH + " characters");
        }
        String likeKeyword = trimmedKeyword.isEmpty()
                ? null
                : ProjectServiceImpl.escapeLike(trimmedKeyword);

        if (excludeProjectId != null) {
            if (projectRepository.findByProjectIdAndDeletedAtIsNull(excludeProjectId).isEmpty()) {
                throw new ResourceNotFoundException("Project", "projectId", excludeProjectId);
            }
            // POP-03: chỉ manager của dự án mới được tìm nhân viên để thêm vào dự án đó.
            if (!ProjectServiceImpl.isActiveProjectManager(
                    projectMemberRepository, excludeProjectId, currentUser.userId())) {
                throw new BusinessException(
                        HttpStatus.FORBIDDEN,
                        ErrorCode.FORBIDDEN_ACCESS,
                        "Only the project manager can search users to add to this project");
            }
        }

        List<SelectableUserResponse> users = userRepository
                .findSelectableUsers(excludeProjectId, likeKeyword)
                .stream()
                .map(userMapper::toSelectableUser)
                .toList();

        return SelectableUserListResponse.builder().users(users).build();
    }
}
