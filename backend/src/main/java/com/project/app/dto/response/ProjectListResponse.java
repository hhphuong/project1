package com.project.app.dto.response;

import com.project.app.common.response.PageMeta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectListResponse {

    private boolean canCreateProject;
    private List<ProjectSummaryResponse> projects;
    private PageMeta pagination;
}
