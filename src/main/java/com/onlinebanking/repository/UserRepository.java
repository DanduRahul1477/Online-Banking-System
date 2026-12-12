package com.onlinebanking.repository;

import com.onlinebanking.entity.Role;
import com.onlinebanking.entity.User;
import com.onlinebanking.entity.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing User entities.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRoleOrderByCreatedAtDesc(Role role);

    long countByRole(Role role);

    long countByRoleAndStatus(Role role, UserStatus status);
}
