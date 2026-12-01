package com.project.app.repository;

import com.project.app.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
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
}