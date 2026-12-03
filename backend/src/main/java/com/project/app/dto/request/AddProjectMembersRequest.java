package com.project.app.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request API-16: POST /api/v1/projects/{projectId}/members (POP-03).
 * POP-03 chỉ gửi 1 phần tử, nhưng BE nhận mảng theo đúng contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddProjectMembersRequest {

    public static final int MAX_MEMBERS = 100;

    @NotEmpty(message = "社員を選択してください")
    @Size(max = MAX_MEMBERS, message = "一度に追加できる社員は" + MAX_MEMBERS + "名までです")
    @Valid
    private List<MemberItem> members;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MemberItem {

        @NotNull(message = "社員を選択してください")
        private Long userId;

        /** null được hiểu là false (thành viên thường). */
        @JsonProperty("isManager")
        private Boolean isManager;
    }
}
