package com.project.app.dto.response;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMemberResponse {

    private Long userId;
    private String userName;
    private String fullname;
    private String departmentName;

    @JsonProperty("isManager")
    private boolean isManager;

    @JsonGetter("isManager")
    public boolean isManager() {
        return isManager;
    }
}
