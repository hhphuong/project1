package com.project.app.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDailyLogRequest {

    @NotBlank(message = "workDate is required")
    private String workDate;

    @NotBlank(message = "checkInTime is required")
    private String checkInTime;

    @NotBlank(message = "checkOutTime is required")
    private String checkOutTime;

    @NotNull(message = "breakMinutes is required")
    private Integer breakMinutes;

    @NotNull(message = "details is required")
    @Valid
    private List<DailyLogDetailRequest> details;
}
