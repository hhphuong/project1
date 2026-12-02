package com.project.app.service;

import com.project.app.dto.response.ManHoursSummaryResponse;

public interface ManHoursReportService {

    ManHoursSummaryResponse getManHoursSummary(
            String month,
            Integer departmentId,
            Long userId,
            String mode,
            Integer page,
            Integer size);
}

