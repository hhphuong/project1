package com.project.app.mapper;

import com.project.app.dto.response.CreateProjectResponse;
import com.project.app.dto.response.MemberPreviewResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectMemberResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
import com.project.app.entity.Department;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.User;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class ProjectMapper {

    /** Số avatar thành viên tối đa hiển thị trên card SCR-04. */
    public static final int MEMBER_PREVIEW_LIMIT = 3;

    public ProjectDetailResponse toDetailResponse(
            Project project,
            List<ProjectMember> members,
            boolean canAddMember,
            boolean canManageProject,
            boolean canEditProjectCode) {
        List<ProjectMemberResponse> mappedMembers = members == null
                ? List.of()
                : members.stream().map(this::toMemberResponse).toList();

        return ProjectDetailResponse.builder()
                .projectId(project.getProjectId())
                .projectCode(project.getProjectCode())
                .projectName(project.getProjectName())
                .isActive(Boolean.TRUE.equals(project.getIsActive()))
                .canAddMember(canAddMember)
                .canManageProject(canManageProject)
                .canEditProjectCode(canEditProjectCode)
                .members(mappedMembers)
                .build();
    }

    /**
     * API-12: dựng card dự án từ danh sách thành viên active (đã sắp xếp isManager DESC, userName ASC).
     */
    public ProjectSummaryResponse toSummaryResponse(
            Project project,
            List<ProjectMember> members,
            Long currentUserId) {
        List<ProjectMember> safeMembers = members == null ? List.of() : members;

        boolean currentUserIsManager = safeMembers.stream()
                .anyMatch(member -> member.getId() != null
                        && Objects.equals(member.getId().getUserId(), currentUserId)
                        && Boolean.TRUE.equals(member.getIsManager()));

        List<MemberPreviewResponse> previews = safeMembers.stream()
                .limit(MEMBER_PREVIEW_LIMIT)
                .map(this::toMemberPreview)
                .toList();

        return ProjectSummaryResponse.builder()
                .projectId(project.getProjectId())
                .projectCode(project.getProjectCode())
                .projectName(project.getProjectName())
                .isActive(Boolean.TRUE.equals(project.getIsActive()))
                .isManager(currentUserIsManager)
                .memberCount(safeMembers.size())
                .memberPreviews(previews)
                .build();
    }

    /** API-14 / API-18 / API-19: thông tin cơ bản của dự án sau khi tạo / sửa / chuyển trạng thái. */
    public CreateProjectResponse toCreateResponse(Project project) {
        return CreateProjectResponse.builder()
                .projectId(project.getProjectId())
                .projectCode(project.getProjectCode())
                .projectName(project.getProjectName())
                .isActive(Boolean.TRUE.equals(project.getIsActive()))
                .build();
    }

    public MemberPreviewResponse toMemberPreview(ProjectMember member) {
        User user = member.getUser();
        return MemberPreviewResponse.builder()
                .userId(member.getId() != null ? member.getId().getUserId() : null)
                .fullname(user != null ? user.getFullname() : null)
                .build();
    }

    public ProjectMemberResponse toMemberResponse(ProjectMember member) {
        User user = member.getUser();
        Department department = user != null ? user.getDepartment() : null;
        return ProjectMemberResponse.builder()
                .userId(member.getId() != null ? member.getId().getUserId() : null)
                .userName(user != null ? user.getUserName() : null)
                .fullname(user != null ? user.getFullname() : null)
                .departmentName(department != null ? department.getDepartmentName() : null)
                .isManager(Boolean.TRUE.equals(member.getIsManager()))
                .build();
    }
}
