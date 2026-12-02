package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * API-12: một dự án trong danh sách (card trên SCR-04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectSummaryResponse {

    private Long projectId;
    private String projectCode;
    private String projectName;

    @JsonProperty("isActive")
    private boolean isActive;

    /** currentUser có is_manager = true trong dự án này. */
    @JsonProperty("isManager")
    private boolean isManager;

    private int memberCount;

    /** Tối đa 3 thành viên để hiển thị avatar. */
    private List<MemberPreviewResponse> memberPreviews;

    @JsonGetter("isActive")
    public boolean isActive() {
        return isActive;
    }

    @JsonGetter("isManager")
    public boolean isManager() {
        return isManager;
    }
}
