package com.onlinebanking.repository;

import com.onlinebanking.entity.Admin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository for managing Admin entities.
 */
public interface AdminRepository extends JpaRepository<Admin, Long> {

    Optional<Admin> findByUserId(Long userId);

    boolean existsByEmployeeCode(String employeeCode);
}
