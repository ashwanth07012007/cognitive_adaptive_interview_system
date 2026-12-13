package com.cognitiveinterviewer.config;

import com.cognitiveinterviewer.user.entity.Role;
import com.cognitiveinterviewer.user.entity.User;
import com.cognitiveinterviewer.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class InitialAdminConfigurationTest {

    @Test
    void shouldCorrectRoleForExistingConfiguredAdministrator() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        User configuredAdmin = new User();
        configuredAdmin.setEmail("admin@example.test");
        configuredAdmin.setRole(Role.CANDIDATE);
        when(users.findByEmail("admin@example.test"))
                .thenReturn(Optional.of(configuredAdmin));

        InitialAdminConfiguration configuration =
                new InitialAdminConfiguration(users, passwordEncoder);
        ReflectionTestUtils.setField(
                configuration,
                "adminEmail",
                "admin@example.test"
        );

        configuration.run(null);

        assertEquals(Role.ADMIN, configuredAdmin.getRole());
        verify(users).save(configuredAdmin);
        verifyNoInteractions(passwordEncoder);
    }
}
