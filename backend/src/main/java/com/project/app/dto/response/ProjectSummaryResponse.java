package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectSummaryResponse {

    private Long projectId;
    private String projectCode;
    private String projectName;

    @JsonProperty("isActive")
    private boolean active;

    @JsonProperty("isManager")
    private boolean manager;

    private int memberCount;
    private List<ProjectMemberPreviewResponse> memberPreviews;
}
