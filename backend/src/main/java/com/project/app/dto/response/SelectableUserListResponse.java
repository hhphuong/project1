package com.project.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Response API-15: GET /api/v1/users/selectable. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelectableUserListResponse {

    private List<SelectableUserResponse> users;
}
