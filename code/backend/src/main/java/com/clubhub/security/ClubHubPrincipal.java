package com.clubhub.security;

// What every signed-in ClubHub user has, whether a student (StudentPrincipal) or the administrator (AdminPrincipal)
// Controllers take @AuthenticationPrincipal ClubHubPrincipal, so a signed-in administrator is never
// mistaken for a signed-out visitor, which a StudentPrincipal parameter would do (FR-009.1)
// An abstract class, not an interface, on purpose: Spring Data fills interface-typed controller parameters with an
// empty stand-in object before Spring Security can put the signed-in user there
public abstract class ClubHubPrincipal {
    // Shown in the header as "Signed in as ..." with sec:authentication="principal.firstName" (FR-010-11)
    public abstract String getFirstName();

    // The signed-in student's database ID, or null for the administrator, who has no student profile
    public abstract Long getStudentId();

    // True only for the administrator (ROLE_ADMIN)
    public abstract boolean isAdmin();
}
