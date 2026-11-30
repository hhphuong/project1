package com.project.app.repository;

import com.project.app.entity.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface HolidayRepository extends JpaRepository<Holiday, Integer> {

    List<Holiday> findByHolidayDateBetweenAndDeletedAtIsNull(LocalDate startDate, LocalDate endDate);
}
