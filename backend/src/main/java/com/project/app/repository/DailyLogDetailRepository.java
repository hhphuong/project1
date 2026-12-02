package com.project.app.repository;

import com.project.app.entity.DailyLogDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
}
