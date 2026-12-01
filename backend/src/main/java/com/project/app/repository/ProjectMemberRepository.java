package com.project.app.repository;

import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    List<ProjectMember> findByIdUserIdAndDeletedAtIsNull(Long userId);

    List<ProjectMember> findByIdProjectIdInAndDeletedAtIsNull(Collection<Long> projectIds);
}
