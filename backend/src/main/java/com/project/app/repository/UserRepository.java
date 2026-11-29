package com.project.app.repository;

import com.project.app.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("SELECT u FROM User u JOIN FETCH u.department "
            + "WHERE u.userName = :userName AND u.deletedAt IS NULL")
    Optional<User> findActiveByUserName(@Param("userName") String userName);

    @Query("SELECT u FROM User u JOIN FETCH u.department "
            + "WHERE u.userId = :userId AND u.deletedAt IS NULL")
    Optional<User> findActiveById(@Param("userId") Long userId);
}
