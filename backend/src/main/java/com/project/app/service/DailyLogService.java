package com.project.app.service;

import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogListResponse;

public interface DailyLogService {

    DailyLogListResponse getMonthlyDailyLogs(
            String month,
            Long userId,
            boolean recordedOnly,
            Integer page,
            Integer size);

    DailyLogDetailResponse getDailyLogDetail(String workDate, Long userId);
}
