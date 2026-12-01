package com.project.app.service;

import com.project.app.dto.request.CreateDailyLogRequest;
import com.project.app.dto.request.UpdateDailyLogRequest;
import com.project.app.dto.response.DailyLogDetailResponse;
import com.project.app.dto.response.DailyLogListResponse;
import com.project.app.dto.response.DailyLogSaveResponse;

public interface DailyLogService {

    DailyLogListResponse getMonthlyDailyLogs(
            String month,
            Long userId,
            boolean recordedOnly,
            Integer page,
            Integer size);

    DailyLogDetailResponse getDailyLogByWorkDate(String workDate, Long userId);

    DailyLogSaveResponse createDailyLog(CreateDailyLogRequest request);

    DailyLogSaveResponse updateDailyLog(Long dailyId, UpdateDailyLogRequest request);
}
