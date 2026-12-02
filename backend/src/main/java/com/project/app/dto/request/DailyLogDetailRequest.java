package com.project.app.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyLogDetailRequest {

    @NotNull(message = "projectId is required")
    private Long projectId;

    @NotNull(message = "taskId is required")
    private Long taskId;

    @NotNull(message = "effortMinutes is required")
    private Integer effortMinutes;
}
