package com.project.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request API-18: PUT /api/v1/projects/{projectId} (POP-04 chế độ sửa).
 * projectCode chỉ đổi được khi dự án chưa có giờ công (kiểm tra ở Service).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProjectRequest {

    @NotBlank(message = "プロジェクト名を入力してください")
    @Size(max = CreateProjectRequest.PROJECT_NAME_MAX_LENGTH,
            message = "プロジェクト名は" + CreateProjectRequest.PROJECT_NAME_MAX_LENGTH + "文字以内で入力してください")
    private String projectName;

    @NotBlank(message = "プロジェクトコードを入力してください")
    @Size(max = CreateProjectRequest.PROJECT_CODE_MAX_LENGTH,
            message = "プロジェクトコードは" + CreateProjectRequest.PROJECT_CODE_MAX_LENGTH + "文字以内で入力してください")
    private String projectCode;
}
