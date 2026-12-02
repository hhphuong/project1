package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskOptionResponse {

    private Long taskId;
    private String taskCode;
    private String taskName;

    @JsonProperty("isCommon")
    private boolean common;
}
