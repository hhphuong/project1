package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * API-13: chi tiết dự án & thành viên (POP-02).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDetailResponse {

    private Long projectId;
    private String projectCode;
    private String projectName;

    @JsonProperty("isActive")
    private boolean isActive;

    private boolean canAddMember;

    /** MANAGER và là manager active của dự án -> được sửa (API-18) / chuyển trạng thái (API-19). */
    private boolean canManageProject;

    /** canManageProject && dự án đang hoạt động && chưa có giờ công -> được đổi projectCode (API-18). */
    private boolean canEditProjectCode;

    private List<ProjectMemberResponse> members;

    @JsonGetter("isActive")
    public boolean isActive() {
        return isActive;
    }
}
