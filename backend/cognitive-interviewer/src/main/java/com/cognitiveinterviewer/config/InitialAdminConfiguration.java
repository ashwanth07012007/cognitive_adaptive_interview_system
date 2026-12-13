package com.cognitiveinterviewer.config;

import com.cognitiveinterviewer.user.entity.Role;
import com.cognitiveinterviewer.user.entity.User;
import com.cognitiveinterviewer.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class InitialAdminConfiguration implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(InitialAdminConfiguration.class);
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:admin@cognitive.local}")
    private String adminEmail;

    @Value("${app.admin.password:ChangeMeNow!}")
    private String adminPassword;

    @Value("${app.admin.name:Platform Administrator}")
    private String adminName;

    public InitialAdminConfiguration(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String normalizedEmail = adminEmail.trim().toLowerCase();
        var existingAdmin = userRepository.findByEmail(normalizedEmail);
        if (existingAdmin.isPresent()) {
            User configuredAdmin = existingAdmin.get();
            if (configuredAdmin.getRole() != Role.ADMIN) {
                configuredAdmin.setRole(Role.ADMIN);
                userRepository.save(configuredAdmin);
                log.info("Assigned ADMIN role to the configured administrator account.");
            }
            return;
        }

        User admin = new User();
        admin.setFullName(adminName.trim());
        admin.setEmail(normalizedEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
    }
}
