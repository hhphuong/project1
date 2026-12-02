package com.project.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request API-14: POST /api/v1/projects (POP-04).
 * Độ dài tối đa khớp DDL `projects` (project_name VARCHAR(75), project_code VARCHAR(20)).
 * POP-04 không gửi memberIds; trường này giữ theo contract (tùy chọn).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectRequest {

    public static final int PROJECT_NAME_MAX_LENGTH = 75;
    public static final int PROJECT_CODE_MAX_LENGTH = 20;
    public static final int MAX_MEMBERS = 100;

    @NotBlank(message = "プロジェクト名を入力してください")
    @Size(max = PROJECT_NAME_MAX_LENGTH,
            message = "プロジェクト名は" + PROJECT_NAME_MAX_LENGTH + "文字以内で入力してください")
    private String projectName;

    @NotBlank(message = "プロジェクトコードを入力してください")
    @Size(max = PROJECT_CODE_MAX_LENGTH,
            message = "プロジェクトコードは" + PROJECT_CODE_MAX_LENGTH + "文字以内で入力してください")
    private String projectCode;

    @Size(max = MAX_MEMBERS, message = "一度に追加できる社員は" + MAX_MEMBERS + "名までです")
    private List<@NotNull(message = "社員を選択してください") Long> memberIds;
}
