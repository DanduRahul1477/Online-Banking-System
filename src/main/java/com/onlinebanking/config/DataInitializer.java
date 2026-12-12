package com.onlinebanking.config;

import com.onlinebanking.entity.Admin;
import com.onlinebanking.entity.Role;
import com.onlinebanking.entity.User;
import com.onlinebanking.entity.UserStatus;
import com.onlinebanking.repository.AdminRepository;
import com.onlinebanking.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds a default Administrator account on application startup if one does not already exist.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.default-email}")
    private String adminEmail;

    @Value("${app.admin.default-password}")
    private String adminPassword;

    @Value("${app.admin.default-name}")
    private String adminName;

    public DataInitializer(
            UserRepository userRepository,
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        String normalizedEmail = adminEmail.trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            return;
        }

        User adminUser = new User();
        adminUser.setFullName(adminName);
        adminUser.setEmail(normalizedEmail);
        adminUser.setPassword(passwordEncoder.encode(adminPassword));
        adminUser.setPhone("9999999999");
        adminUser.setAddress("Head Office, Digital Banking Tower");
        adminUser.setRole(Role.ADMIN);
        adminUser.setStatus(UserStatus.ACTIVE);
        User savedUser = userRepository.save(adminUser);

        Admin admin = new Admin();
        admin.setUser(savedUser);
        admin.setEmployeeCode("ADM-0001");
        admin.setDepartment("Core Banking Operations");
        admin.setDesignation("Chief Bank Administrator");
        admin.setAccessLevel("SUPER_ADMIN");
        adminRepository.save(admin);
    }
}
