package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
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
public class DailyLogDetailResponse {

    private Long userId;
    private String userName;
    private String fullname;
    private String workDate;
    private String dayOfWeek;

    @JsonProperty("isLocked")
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

    @JsonGetter("isLocked")
    public boolean isLocked() {
        return isLocked;
    }
}
