package com.project.app.dto.response;

import com.project.app.common.response.PageMeta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * API-12: danh sách dự án có phân trang (SCR-04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectListResponse {

    /** true khi currentUser là MANAGER -> hiện nút `+ 新規プロジェクト`. */
    private boolean canCreateProject;

    private List<ProjectSummaryResponse> projects;
    private PageMeta pagination;
}
