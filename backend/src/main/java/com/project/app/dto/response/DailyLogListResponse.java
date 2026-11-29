package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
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
public class DailyLogListResponse {

    private String yearMonth;

    @JsonProperty("isLocked")
    private boolean isLocked;

    private String lockDeadline;
    private DailyLogSummaryResponse summary;
    private List<DailyLogItemResponse> days;
    private PageMeta pagination;

    @JsonGetter("isLocked")
    public boolean isLocked() {
        return isLocked;
    }
}
