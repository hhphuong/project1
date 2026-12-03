package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyLogItemResponse {

    private String workDate;
    private String dayOfWeek;
    private String dayType;
    private String holidayName;
    private String holidayType;
    private Long dailyId;
    private String checkInTime;
    private String checkOutTime;
    private Integer breakMinutes;
    private Integer regularMinutes;
    private Integer overtimeMinutes;
    private Integer actualMinutes;
    private boolean canEdit;
}
