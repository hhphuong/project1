package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API-14: kết quả tạo dự án mới (POP-04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectResponse {

    private Long projectId;
    private String projectCode;
    private String projectName;

    @JsonProperty("isActive")
    private boolean isActive;

    @JsonGetter("isActive")
    public boolean isActive() {
        return isActive;
    }
}
