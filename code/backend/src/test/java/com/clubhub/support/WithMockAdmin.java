package com.clubhub.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.clubhub.entities.Administrator;
import com.clubhub.security.AdminPrincipal;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContext;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

// Runs a test as the signed-in administrator, the same kind of user the real app signs in (an AdminPrincipal, ROLE_ADMIN)
// Like @WithMockStudent: the account is made up and never saved, which is fine because no administrator action
// reads the administrator back from the database (FR-009.1)
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@WithSecurityContext(factory = WithMockAdmin.Factory.class)
public @interface WithMockAdmin {

    // Spring Security calls this before each test to build the signed-in administrator
    class Factory implements WithSecurityContextFactory<WithMockAdmin> {
        @Override
        public SecurityContext createSecurityContext(WithMockAdmin annotation) {
            AdminPrincipal principal = new AdminPrincipal(new Administrator("admin", "not-a-real-hash"));

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
            return context;
        }
    }
}
