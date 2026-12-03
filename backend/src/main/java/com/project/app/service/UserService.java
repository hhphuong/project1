package com.project.app.service;

import com.project.app.dto.response.SelectableUserListResponse;

public interface UserService {

    /**
     * API-15: danh sách nhân viên có thể thêm vào dự án (POP-03). Chỉ MANAGER.
     *
     * @param excludeProjectId tùy chọn, loại các thành viên đang active của dự án này
     * @param keyword          tùy chọn, tìm theo userName / fullname (trim, <= 100 ký tự)
     */
    SelectableUserListResponse getSelectableUsers(Long excludeProjectId, String keyword);
}
