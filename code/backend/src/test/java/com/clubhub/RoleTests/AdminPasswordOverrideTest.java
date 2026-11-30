package com.clubhub.RoleTests;

import com.clubhub.entities.Administrator;
import com.clubhub.repository.AdministratorRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FR-009-01: a deployed server replaces the default password by setting CLUBHUB_ADMIN_PASSWORD (NFR-009-03).
 * Set here as a property, which Spring reads the same way as the environment variable on Railway.
 */
@SpringBootTest(properties = "CLUBHUB_ADMIN_PASSWORD=Deployed-Secret-42")
@ActiveProfiles("test")
public class AdminPasswordOverrideTest {

    @Autowired
    private AdministratorRepository administratorRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    public void environmentVariableReplacesTheDefaultPassword() {
        Administrator admin = administratorRepository.findByUsername("admin").orElseThrow();

        assertThat(passwordEncoder.matches("Deployed-Secret-42", admin.getPassword())).isTrue();
        assertThat(passwordEncoder.matches("1234", admin.getPassword())).isFalse();
    }
}
