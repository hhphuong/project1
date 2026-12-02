package com.project.app.repository;

import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    List<ProjectMember> findByIdUserIdAndDeletedAtIsNull(Long userId);

    List<ProjectMember> findByIdProjectIdInAndDeletedAtIsNull(Collection<Long> projectIds);

    /** Kiểm tra user có đang là thành viên active của dự án hay không. */
    boolean existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(Long projectId, Long userId);

    /** POP-02 / API-13: thành viên active của dự án, kèm user + department (tránh N+1). */
    @Query("""
            SELECT pm FROM ProjectMember pm
            JOIN FETCH pm.user u
            LEFT JOIN FETCH u.department
            WHERE pm.id.projectId = :projectId
              AND pm.deletedAt IS NULL
              AND u.deletedAt IS NULL
            ORDER BY pm.isManager DESC, u.userName ASC
            """)
    List<ProjectMember> findActiveMembersWithUser(@Param("projectId") Long projectId);

    /** SCR-04 / API-12: thành viên active của nhiều dự án trong 1 query (tránh N+1 khi dựng card). */
    @Query("""
            SELECT pm FROM ProjectMember pm
            JOIN FETCH pm.user u
            WHERE pm.id.projectId IN :projectIds
              AND pm.deletedAt IS NULL
              AND u.deletedAt IS NULL
            ORDER BY pm.id.projectId ASC, pm.isManager DESC, u.userName ASC
            """)
    List<ProjectMember> findActiveMembersWithUserByProjectIds(
            @Param("projectIds") Collection<Long> projectIds);
}
