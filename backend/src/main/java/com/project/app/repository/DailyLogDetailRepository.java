package com.project.app.repository;

import com.project.app.entity.DailyLogDetail;
import com.project.app.repository.projection.ManHoursAggregationProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface DailyLogDetailRepository extends JpaRepository<DailyLogDetail, Long> {

    List<DailyLogDetail> findByDailyIdAndDeletedAtIsNullOrderByLogDetailIdAsc(Long dailyId);

    @Query("""
            SELECT d FROM DailyLogDetail d
            JOIN FETCH d.project
            JOIN FETCH d.task
            WHERE d.dailyId = :dailyId
              AND d.deletedAt IS NULL
            ORDER BY d.logDetailId ASC
            """)
    List<DailyLogDetail> findActiveDetailsWithProjectAndTask(@Param("dailyId") Long dailyId);

    /**
     * API-13 / API-18 (quản lý dự án): dự án đã có giờ công chưa.
     * Đã có -> không cho đổi projectCode (báo cáo Man-hours / CSV hiển thị mã hiện tại).
     */
    boolean existsByProject_ProjectIdAndDeletedAtIsNull(Long projectId);

    /**
     * API-10 (SCR-06): Tổng hợp 1 — Dự án & Công việc (PROJECT_TASK).
     */
    @Query("""
            SELECT p.projectCode AS primaryCode,
                   p.projectName AS primaryName,
                   t.taskCode AS secondaryCode,
                   t.taskName AS secondaryName,
                   SUM(dld.effortMinutes) AS totalMinutes
            FROM DailyLogDetail dld
            JOIN DailyLog dl ON dl.dailyId = dld.dailyId
            JOIN User u ON u.userId = dl.userId
            JOIN Department dept ON dept.departmentId = u.departmentId
            JOIN dld.project p
            JOIN dld.task t
            WHERE dld.deletedAt IS NULL
              AND dl.deletedAt IS NULL
              AND u.deletedAt IS NULL
              AND dept.deletedAt IS NULL
              AND p.deletedAt IS NULL
              AND t.deletedAt IS NULL
              AND dl.workDate BETWEEN :startDate AND :endDate
              AND (:departmentId IS NULL OR u.departmentId = :departmentId)
              AND (:userId IS NULL OR dl.userId = :userId)
            GROUP BY p.projectId, p.projectCode, p.projectName, t.taskId, t.taskCode, t.taskName
            ORDER BY p.projectCode ASC, t.taskCode ASC
            """)
    List<ManHoursAggregationProjection> aggregateByProjectTask(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("departmentId") Integer departmentId,
            @Param("userId") Long userId);

    /**
     * API-10 (SCR-06): Tổng hợp 2 — Phòng ban & Công việc (DEPARTMENT_TASK).
     */
    @Query("""
            SELECT dept.departmentCode AS primaryCode,
                   dept.departmentName AS primaryName,
                   t.taskCode AS secondaryCode,
                   t.taskName AS secondaryName,
                   SUM(dld.effortMinutes) AS totalMinutes
            FROM DailyLogDetail dld
            JOIN DailyLog dl ON dl.dailyId = dld.dailyId
            JOIN User u ON u.userId = dl.userId
            JOIN Department dept ON dept.departmentId = u.departmentId
            JOIN dld.project p
            JOIN dld.task t
            WHERE dld.deletedAt IS NULL
              AND dl.deletedAt IS NULL
              AND u.deletedAt IS NULL
              AND dept.deletedAt IS NULL
              AND p.deletedAt IS NULL
              AND t.deletedAt IS NULL
              AND dl.workDate BETWEEN :startDate AND :endDate
              AND (:departmentId IS NULL OR u.departmentId = :departmentId)
              AND (:userId IS NULL OR dl.userId = :userId)
            GROUP BY dept.departmentId, dept.departmentCode, dept.departmentName, t.taskId, t.taskCode, t.taskName
            ORDER BY dept.departmentCode ASC, t.taskCode ASC
            """)
    List<ManHoursAggregationProjection> aggregateByDepartmentTask(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("departmentId") Integer departmentId,
            @Param("userId") Long userId);

    /**
     * API-10 (SCR-06): Tổng hợp 3 — Phòng ban & Dự án (DEPARTMENT_PROJECT).
     */
    @Query("""
            SELECT dept.departmentCode AS primaryCode,
                   dept.departmentName AS primaryName,
                   p.projectCode AS secondaryCode,
                   p.projectName AS secondaryName,
                   SUM(dld.effortMinutes) AS totalMinutes
            FROM DailyLogDetail dld
            JOIN DailyLog dl ON dl.dailyId = dld.dailyId
            JOIN User u ON u.userId = dl.userId
            JOIN Department dept ON dept.departmentId = u.departmentId
            JOIN dld.project p
            JOIN dld.task t
            WHERE dld.deletedAt IS NULL
              AND dl.deletedAt IS NULL
              AND u.deletedAt IS NULL
              AND dept.deletedAt IS NULL
              AND p.deletedAt IS NULL
              AND t.deletedAt IS NULL
              AND dl.workDate BETWEEN :startDate AND :endDate
              AND (:departmentId IS NULL OR u.departmentId = :departmentId)
              AND (:userId IS NULL OR dl.userId = :userId)
            GROUP BY dept.departmentId, dept.departmentCode, dept.departmentName, p.projectId, p.projectCode, p.projectName
            ORDER BY dept.departmentCode ASC, p.projectCode ASC
            """)
    List<ManHoursAggregationProjection> aggregateByDepartmentProject(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("departmentId") Integer departmentId,
            @Param("userId") Long userId);
}
