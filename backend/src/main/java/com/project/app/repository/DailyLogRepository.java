package com.project.app.repository;

import com.project.app.entity.DailyLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailyLogRepository extends JpaRepository<DailyLog, Long> {

    List<DailyLog> findByUserIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateAsc(
            Long userId, LocalDate startDate, LocalDate endDate);

    Optional<DailyLog> findByUserIdAndWorkDateAndDeletedAtIsNull(Long userId, LocalDate workDate);

    Optional<DailyLog> findByDailyIdAndDeletedAtIsNull(Long dailyId);

    boolean existsByUserIdAndWorkDateAndDeletedAtIsNull(Long userId, LocalDate workDate);
}
