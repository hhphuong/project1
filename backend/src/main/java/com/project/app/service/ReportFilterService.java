package com.project.app.service;

import com.project.app.dto.response.ReportFilterResponse;

public interface ReportFilterService {

    ReportFilterResponse getFilters(Integer departmentId, Long userId, String keyword);
}
