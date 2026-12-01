package com.clubhub.security;

import java.util.Collection;
import java.util.List;

import com.clubhub.entities.Administrator;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

// The signed-in administrator as Spring Security sees them, stored in the session after sign-in (FR-009-02)
// Copies the few fields it needs instead of holding the Administrator entity, like StudentPrincipal
public class AdminPrincipal extends ClubHubPrincipal implements UserDetails, CredentialsContainer {
    private final String username;
    private String passwordHash; // not final: eraseCredentials() clears it once sign-in is checked

    public AdminPrincipal(Administrator administrator) {
        this.username = administrator.getUsername();
        this.passwordHash = administrator.getPassword();
    }

    // The header shows "Signed in as Administrator"
    @Override
    public String getFirstName() {
        return "Administrator";
    }

    // The administrator has no student profile
    @Override
    public Long getStudentId() {
        return null;
    }

    @Override
    public boolean isAdmin() {
        return true;
    }

    // SecurityConfig lets only ROLE_ADMIN into /admin/** (NFR-009-01)
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    // Spring compares the typed password against this BCrypt hash at sign-in
    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    // Spring calls this after a successful sign-in, so the hash never sits in the session (NFR-009-03)
    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    // The account never expires, locks or gets disabled
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
