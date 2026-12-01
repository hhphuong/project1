package com.project.app.mapper;

import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectMemberResponse;
import com.project.app.entity.Department;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.User;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProjectMapper {

    public ProjectDetailResponse toDetailResponse(
            Project project,
            List<ProjectMember> members,
            boolean canAddMember) {
        List<ProjectMemberResponse> mappedMembers = members == null
                ? List.of()
                : members.stream().map(this::toMemberResponse).toList();

        return ProjectDetailResponse.builder()
                .projectId(project.getProjectId())
                .projectCode(project.getProjectCode())
                .projectName(project.getProjectName())
                .isActive(Boolean.TRUE.equals(project.getIsActive()))
                .canAddMember(canAddMember)
                .members(mappedMembers)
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
