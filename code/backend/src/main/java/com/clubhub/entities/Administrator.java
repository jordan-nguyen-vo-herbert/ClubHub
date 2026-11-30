package com.clubhub.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

// The ClubHub administrator account, who reviews club registrations and moderates clubs (FR-009-01)
// Stored apart from Student on purpose: an administrator has no WSU ID, can't join clubs and never appears
// in a member list or a WSU ID lookup (NFR-009-04). AdminAccountSetup creates and updates it at startup
@Entity
public class Administrator {
    @Id
    @GeneratedValue(strategy=GenerationType.AUTO)
    private Long id;
    // What the administrator types in the sign-in form's email field, stored in lowercase, e.g. "admin"
    @Column(unique = true, nullable = false)
    private String username;
    // Always a BCrypt hash, never the typed password (NFR-009-03)
    @Column(nullable = false)
    private String password;

    // Usage of default constructor  Java persistence API (JPA)
    protected Administrator() {}

    /**
     * Creates the administrator account.
     *
     * @param username     the sign-in name, already in lowercase
     * @param passwordHash the BCrypt hash of the password
     */
    public Administrator(String username, String passwordHash) {
        this.username = username;
        this.password = passwordHash;
    }

    // Replaces the stored hash when the password setting changes (AdminAccountSetup)
    public void replacePasswordHash(String passwordHash) {
        this.password = passwordHash;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    // Returns the BCrypt hash, only Spring Security reads it at sign-in
    public String getPassword() {
        return password;
    }
}
