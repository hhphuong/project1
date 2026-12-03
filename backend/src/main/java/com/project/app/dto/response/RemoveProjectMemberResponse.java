package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Response API-17: thành viên vừa được gỡ (xóa mềm) khỏi dự án. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemoveProjectMemberResponse {

    private Long projectId;
    private Long userId;
}
