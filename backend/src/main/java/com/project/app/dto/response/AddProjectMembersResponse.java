package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Response API-16: số thành viên đã thêm mới hoặc khôi phục. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddProjectMembersResponse {

    private Long projectId;
    private int addedCount;
}
