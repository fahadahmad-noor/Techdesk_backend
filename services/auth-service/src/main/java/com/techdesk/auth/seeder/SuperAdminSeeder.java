package com.techdesk.auth.seeder;

import com.techdesk.auth.entity.SuperAdmin;
import com.techdesk.auth.repository.SuperAdminRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class SuperAdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminSeeder.class);

    private final SuperAdminRepository superAdminRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${techdesk.admin.email}")
    private String adminEmail;

    @Value("${techdesk.admin.password}")
    private String adminPassword;

    @Value("${techdesk.admin.first-name}")
    private String adminFirstName;

    @Value("${techdesk.admin.last-name}")
    private String adminLastName;

    public SuperAdminSeeder(SuperAdminRepository superAdminRepository, PasswordEncoder passwordEncoder) {
        this.superAdminRepository = superAdminRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (superAdminRepository.count() == 0) {
            log.info("No Super Admins found. Provisioning initial Super Admin from environment secrets...");

            SuperAdmin superAdmin = new SuperAdmin();
            superAdmin.setId(UUID.randomUUID());
            superAdmin.setEmail(adminEmail);
            superAdmin.setPasswordHash(passwordEncoder.encode(adminPassword));
            superAdmin.setFirstName(adminFirstName);
            superAdmin.setLastName(adminLastName);
            superAdmin.setRole("SUPER_ADMIN");
            superAdmin.setStatus("ACTIVE");
            superAdmin.setCreatedAt(LocalDateTime.now());

            superAdminRepository.save(superAdmin);

            log.info("Successfully provisioned initial Super Admin: {}", adminEmail);
        } else {
            log.debug("Super Admin already exists. Skipping initialization.");
        }
    }
}
