package com.project.app.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request API-19: PATCH /api/v1/projects/{projectId}/status (POP-02).
 * isActive = false -> kết thúc dự án (稼働中 -> 終了); true -> mở lại (終了 -> 稼働中).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProjectStatusRequest {

    @NotNull(message = "isActiveを指定してください")
    @JsonProperty("isActive")
    private Boolean isActive;
}
