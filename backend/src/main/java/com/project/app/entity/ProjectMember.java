package com.project.app.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng project_members (PK phức hợp project_id + user_id).
 * Khi thêm lại thành viên từng bị soft-delete phải UPDATE deleted_at = NULL thay vì INSERT (API-16).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "project_members")
public class ProjectMember extends BaseEntity {

    @EmbeddedId
    private ProjectMemberId id;

    @Builder.Default
    @Column(name = "is_manager", nullable = false)
    private Boolean isManager = false;

    /** Quan hệ chỉ-đọc cùng cột user_id (để lấy fullname, departmentName khi hiển thị thành viên). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;
}
