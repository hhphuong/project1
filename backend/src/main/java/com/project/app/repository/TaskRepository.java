package com.project.app.repository;

import com.project.app.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    @Query("""
            SELECT t FROM Task t
            WHERE t.deletedAt IS NULL
              AND (t.departmentId = :departmentId OR t.departmentId IS NULL)
            ORDER BY t.taskCode ASC
            """)
    List<Task> findActiveByDepartmentOrCommon(@Param("departmentId") Integer departmentId);

    List<Task> findByTaskIdInAndDeletedAtIsNull(Collection<Long> taskIds);

    Optional<Task> findByTaskIdAndDeletedAtIsNull(Long taskId);
}