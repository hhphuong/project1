package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyLogDetailResponse {

    private String workDate;
    private boolean isLocked;
    private boolean exists;
    private Long dailyId;
    private String checkInTime;
    private String checkOutTime;
    private Integer breakMinutes;
    private Integer regularMinutes;
    private Integer overtimeMinutes;
    private Integer actualMinutes;
    private List<DailyLogDetailItemResponse> details;
}
