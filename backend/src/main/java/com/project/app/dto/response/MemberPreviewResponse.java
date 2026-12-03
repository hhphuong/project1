package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API-12: thành viên rút gọn để hiển thị avatar trên card dự án (SCR-04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberPreviewResponse {

    private Long userId;
    private String fullname;
}
