package com.project.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Request API-01. userName cho phép khoảng trắng (VD: 'sato kenji') -> không đặt regex.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    @NotBlank(message = "アカウントを入力してください")
    @Size(max = 50, message = "アカウントは50文字以内で入力してください")
    private String userName;

    @NotBlank(message = "パスワードを入力してください")
    @ToString.Exclude
    private String password;
}
