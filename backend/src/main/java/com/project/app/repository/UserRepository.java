package com.project.app.repository;

import com.project.app.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUserIdAndDeletedAtIsNull(Long userId);

    Optional<User> findByUserNameAndDeletedAtIsNull(String userName);

    /** SCR-01: kèm department (LEFT JOIN FETCH) để trả departmentName. */
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.department "
            + "WHERE u.userName = :userName AND u.deletedAt IS NULL")
    Optional<User> findActiveByUserName(@Param("userName") String userName);

    /** SCR-01: kèm department (LEFT JOIN FETCH) để trả departmentName. */
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.department "
            + "WHERE u.userId = :userId AND u.deletedAt IS NULL")
    Optional<User> findActiveById(@Param("userId") Long userId);

    @Query("""
            SELECT u FROM User u
            WHERE u.deletedAt IS NULL
              AND (:departmentId IS NULL OR u.departmentId = :departmentId)
              AND (:keyword IS NULL OR LOWER(u.userName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(u.fullname) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY u.userName ASC
            """)
    List<User> findActiveUsersForFilter(
            @Param("departmentId") Integer departmentId,
            @Param("keyword") String keyword);

    /**
     * POP-03 / API-15: nhân viên chưa xóa mềm có thể thêm vào dự án (kèm department, tránh N+1).
     *
     * @param excludeProjectId null = không loại ai; khác null = loại thành viên ĐANG active của dự án
     *                         (người từng bị xóa mềm khỏi dự án vẫn hiện để có thể khôi phục)
     * @param keyword          null = không lọc; đã được escape ký tự `!`, `%`, `_` bằng ký tự escape `!`
     */
    @Query("""
            SELECT u FROM User u
            LEFT JOIN FETCH u.department
            WHERE u.deletedAt IS NULL
              AND (:keyword IS NULL
                   OR LOWER(u.userName) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
                   OR LOWER(u.fullname) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!')
              AND (:excludeProjectId IS NULL OR NOT EXISTS (
                    SELECT 1 FROM ProjectMember pm
                    WHERE pm.id.projectId = :excludeProjectId
                      AND pm.id.userId = u.userId
                      AND pm.deletedAt IS NULL))
            ORDER BY u.userName ASC
            """)
    List<User> findSelectableUsers(
            @Param("excludeProjectId") Long excludeProjectId,
            @Param("keyword") String keyword);
}
