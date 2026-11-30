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
    private List<ProjectMemberResponse> members;

    @JsonGetter("isActive")
    public boolean isActive() {
        return isActive;
    }
}
