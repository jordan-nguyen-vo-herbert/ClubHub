package com.clubhub.security;

import java.util.Locale;

import com.clubhub.entities.Administrator;
import com.clubhub.repository.AdministratorRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Runs every time ClubHub starts, like PasswordMigration: makes sure the administrator account exists and has
// the password from the settings (FR-009-01). A deleted administrator comes back at the next start, and changing
// clubhub.admin.password (or CLUBHUB_ADMIN_PASSWORD on a deployed server) changes the password. Running it again
// with the same settings changes nothing.
@Component
public class AdminAccountSetup implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminAccountSetup.class);

    // The default in application.yaml, public in the repository, so fine only on a team member's machine (NFR-009-03)
    private static final String DEFAULT_PASSWORD = "1234";

    private final AdministratorRepository administratorRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final String username;
    private final String password;

    public AdminAccountSetup(AdministratorRepository administratorRepository, PasswordEncoder passwordEncoder,
            Environment environment,
            @Value("${clubhub.admin.username}") String username, // from application.yaml
            @Value("${clubhub.admin.password}") String password) { // application.yaml, or CLUBHUB_ADMIN_PASSWORD
        this.administratorRepository = administratorRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.username = username.trim().toLowerCase(Locale.ROOT); // stored in lowercase, sign-in compares in lowercase
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        Administrator administrator = administratorRepository.findByUsername(username).orElse(null);
        if (administrator == null) {
            administratorRepository.save(new Administrator(username, passwordEncoder.encode(password)));
            log.info("Created the administrator account '{}'", username); // the username only, never the password
        } else if (!passwordEncoder.matches(password, administrator.getPassword())) {
            administrator.replacePasswordHash(passwordEncoder.encode(password));
            administratorRepository.save(administrator);
            log.info("Updated the administrator password from the clubhub.admin.password setting");
        }

        // Anywhere but a team member's machine or the tests, the public default is a security hole
        if (DEFAULT_PASSWORD.equals(password) && !environment.acceptsProfiles(Profiles.of("local", "test"))) {
            log.warn("The administrator still has the default password. Set CLUBHUB_ADMIN_PASSWORD on this server.");
        }
    }
}
