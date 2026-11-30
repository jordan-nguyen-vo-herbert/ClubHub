package com.clubhub.RoleTests;

import com.clubhub.entities.Administrator;
import com.clubhub.repository.AdministratorRepository;
import com.clubhub.security.AdminAccountSetup;
import com.clubhub.security.AdminPrincipal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * White-box tests for the administrator account and its sign-in, FR-009.1 (#62): FR-009-01 and FR-009-02 in
 * specs/features/roles-and-approval/requirements.md. AdminAccountSetup already ran when the test context started.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class AdminAccountTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdministratorRepository administratorRepository;

    @Autowired
    private AdminAccountSetup adminAccountSetup;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * FR-009-01: the account exists after startup, with 1234 stored only as a BCrypt hash (NFR-009-03).
     */
    @Test
    public void startupCreatesTheAdministratorWithAHashedPassword() {
        Administrator admin = administratorRepository.findByUsername("admin").orElseThrow();

        assertThat(admin.getPassword()).isNotEqualTo("1234");
        assertThat(admin.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("1234", admin.getPassword())).isTrue();
    }

    /**
     * FR-009-01: running the setup again brings back a deleted administrator, restores a changed password,
     * and never makes a second account.
     */
    @Test
    public void setupRestoresTheAccountAndItsPasswordWithoutDuplicates() {
        Administrator admin = administratorRepository.findByUsername("admin").orElseThrow();
        admin.replacePasswordHash(passwordEncoder.encode("something-else"));
        administratorRepository.save(admin);

        adminAccountSetup.run(null);
        assertThat(passwordEncoder.matches("1234",
                administratorRepository.findByUsername("admin").orElseThrow().getPassword())).isTrue();

        administratorRepository.deleteAll();
        adminAccountSetup.run(null);
        adminAccountSetup.run(null);
        assertThat(administratorRepository.count()).isEqualTo(1);
        assertThat(administratorRepository.findByUsername("admin")).isPresent();
    }

    /**
     * Scenario: Administrator signs in, with "admin" typed in the email field (FR-009-02).
     */
    @Test
    public void administratorSignsInWithAdminAnd1234() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("admin").password("1234"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withRoles("ADMIN"));

        // Capital letters and spaces around the username don't matter, like a student's email
        mockMvc.perform(formLogin("/login").userParameter("email").user("  Admin ").password("1234"))
                .andExpect(authenticated().withRoles("ADMIN"));
    }

    /**
     * A wrong administrator password gets the same refusal as a wrong student password (NFR-010-02).
     */
    @Test
    public void wrongAdministratorPasswordIsRefused() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("admin").password("12345"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    /**
     * Scenario: Administrator signs in, and the header shows "Administrator" instead of failing (FR-009-02).
     */
    @Test
    public void headerShowsAdministrator() throws Exception {
        AdminPrincipal admin = new AdminPrincipal(administratorRepository.findByUsername("admin").orElseThrow());

        mockMvc.perform(get("/").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Administrator")));
    }
}
