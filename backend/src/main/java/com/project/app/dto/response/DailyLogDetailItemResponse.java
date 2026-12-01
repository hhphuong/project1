package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyLogDetailItemResponse {

    private Long logDetailId;
    private Long projectId;
    private String projectCode;
    private String projectName;
    private Long taskId;
    private String taskCode;
    private String taskName;
    private Integer effortMinutes;
}
