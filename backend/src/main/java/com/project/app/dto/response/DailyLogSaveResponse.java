package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyLogSaveResponse {

    private Long dailyId;
    private String workDate;
    private Integer regularMinutes;
    private Integer overtimeMinutes;
    private Integer actualMinutes;
    private String message;
}
