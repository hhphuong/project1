package com.project.app.service;

import com.project.app.dto.response.ManHoursSummaryResponse;

public interface ManHoursReportService {

    record CsvExportResult(String filename, byte[] content) {
    }

    ManHoursSummaryResponse getManHoursSummary(
            String month,
            Integer departmentId,
            Long userId,
            String mode,
            Integer page,
            Integer size);

    CsvExportResult exportManHoursCsv(
            String type,
            String month,
            Integer departmentId,
            Long userId);
}

