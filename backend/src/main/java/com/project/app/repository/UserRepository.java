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
}
