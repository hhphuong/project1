package com.project.app.dto.response;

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
public class ManHoursSummaryResponse {

    private String yearMonth;
    private String mode;
    private long totalMinutes;
    private String totalFormatted;
    private List<ManHoursItemResponse> items;
    private PageMeta pagination;
}

