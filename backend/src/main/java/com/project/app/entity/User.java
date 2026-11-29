package com.project.app.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Locale;

/**
 * Bảng users. Lưu ý: role trong DB có thể là chữ thường ('manager'/'staff') -> luôn chuẩn hóa
 * (getNormalizedRole() hoặc {@link com.project.app.security.Role#from(String)}). Không bao giờ trả password.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name", nullable = false, unique = true, length = 50)
    private String userName;

    /** Cột FK chính để đọc/ghi phòng ban. */
    @Column(name = "department_id", nullable = false)
    private Integer departmentId;

    /** Quan hệ chỉ-đọc cùng cột department_id (để lấy departmentName khi cần, VD: SCR-01). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", insertable = false, updatable = false)
    private Department department;

    @Column(name = "fullname", nullable = false, length = 50)
    private String fullname;

    @Column(name = "password", nullable = false, length = 255)
    private String password;

    @Column(name = "role", nullable = false, length = 20)
    private String role;

    public String getNormalizedRole() {
        return role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
    }
}
