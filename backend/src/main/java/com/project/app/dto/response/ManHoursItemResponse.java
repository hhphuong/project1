package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManHoursItemResponse {

    private String primaryCode;
    private String primaryName;
    private String secondaryCode;
    private String secondaryName;
    private long totalMinutes;
    private String totalFormatted;
}

