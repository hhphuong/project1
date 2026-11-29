package com.project.app.service.impl;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.response.DepartmentOptionResponse;
import com.project.app.dto.response.ReportFilterResponse;
import com.project.app.dto.response.UserOptionResponse;
import com.project.app.entity.User;
import com.project.app.mapper.ReportFilterMapper;
import com.project.app.repository.DepartmentRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.ReportFilterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportFilterServiceImpl implements ReportFilterService {

    private final CurrentUserProvider currentUserProvider;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final ReportFilterMapper reportFilterMapper;

    @Override
    public ReportFilterResponse getFilters(Integer departmentId, Long userId, String keyword) {
        CurrentUser currentUser = currentUserProvider.getCurrentUser();
        if (!currentUser.isManager()) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_ACCESS",
                    "Manager role is required");
        }

        Integer selectedDepartmentId = departmentId;
        if (userId != null) {
            User selectedUser = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "userId", userId));
            if (selectedDepartmentId == null) {
                selectedDepartmentId = selectedUser.getDepartmentId();
            }
        }

        List<DepartmentOptionResponse> departments = departmentRepository
                .findByDeletedAtIsNullOrderByDepartmentCodeAsc()
                .stream()
                .map(reportFilterMapper::toDepartmentOption)
                .toList();

        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        List<UserOptionResponse> users = userRepository
                .findActiveUsersForFilter(selectedDepartmentId, normalizedKeyword)
                .stream()
                .map(reportFilterMapper::toUserOption)
                .toList();

        return ReportFilterResponse.builder()
                .departments(departments)
                .users(users)
                .selectedDepartmentId(selectedDepartmentId)
                .build();
    }
}
