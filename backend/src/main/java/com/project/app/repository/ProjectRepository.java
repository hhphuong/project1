package com.project.app.repository;

import com.project.app.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByProjectIdInAndDeletedAtIsNull(Collection<Long> projectIds);

    List<Project> findByProjectIdInAndIsActiveTrueAndDeletedAtIsNullOrderByProjectCodeAsc(Collection<Long> projectIds);

    List<Project> findByProjectIdInAndDeletedAtIsNullOrderByProjectCodeAsc(Collection<Long> projectIds);

    Optional<Project> findByProjectIdAndDeletedAtIsNull(Long projectId);

    List<Project> findByIsActiveTrueAndDeletedAtIsNullOrderByProjectCodeAsc();

    /**
     * API-14 (POP-04): kiểm tra trùng mã dự án.
     * Cố ý KHÔNG lọc deleted_at: DDL đặt UNIQUE(project_code) trên toàn bảng nên mã của dự án đã xóa mềm
     * cũng không thể dùng lại (-> 409 DUPLICATE_PROJECT_CODE, không khôi phục dự án đã xóa mềm).
     * Collation utf8mb4_unicode_ci -> so sánh không phân biệt hoa/thường, khớp ràng buộc UNIQUE của DB.
     */
    boolean existsByProjectCode(String projectCode);

    /**
     * API-18 (POP-04 chế độ sửa): kiểm tra mã mới có trùng dự án KHÁC không (loại trừ chính dự án đang sửa).
     * Không lọc deleted_at, cùng lý do với {@link #existsByProjectCode(String)}.
     */
    boolean existsByProjectCodeAndProjectIdNot(String projectCode, Long projectId);

    /**
     * SCR-04 / API-12: tìm dự án chưa xóa mềm có phân trang.
     *
     * @param memberUserId  null = không lọc theo thành viên (MANAGER); khác null = chỉ dự án user đang tham gia (STAFF)
     * @param managerUserId null = không lọc; khác null = chỉ dự án user là manager active (bộ lọc `管理中`)
     * @param keyword       null = không lọc; đã được escape ký tự `!`, `%`, `_` bằng ký tự escape `!`
     * @param isActive      null = cả active và inactive
     */
    @Query("""
            SELECT p FROM Project p
            WHERE p.deletedAt IS NULL
              AND (:isActive IS NULL OR p.isActive = :isActive)
              AND (:keyword IS NULL
                   OR LOWER(p.projectName) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!')
              AND (:memberUserId IS NULL OR EXISTS (
                    SELECT 1 FROM ProjectMember pm
                    WHERE pm.id.projectId = p.projectId
                      AND pm.id.userId = :memberUserId
                      AND pm.deletedAt IS NULL))
              AND (:managerUserId IS NULL OR EXISTS (
                    SELECT 1 FROM ProjectMember pmm
                    WHERE pmm.id.projectId = p.projectId
                      AND pmm.id.userId = :managerUserId
                      AND pmm.isManager = true
                      AND pmm.deletedAt IS NULL))
            """)
    Page<Project> searchProjects(
            @Param("memberUserId") Long memberUserId,
            @Param("managerUserId") Long managerUserId,
            @Param("keyword") String keyword,
            @Param("isActive") Boolean isActive,
            Pageable pageable);
}
