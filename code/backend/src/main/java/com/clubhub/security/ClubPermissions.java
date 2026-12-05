package com.clubhub.security;

import java.util.Optional;

import com.clubhub.entities.Club;
import com.clubhub.entities.ClubStatus;
import com.clubhub.entities.Student;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

// The one check for "may this signed-in user act as an officer of this club" (NFR-009-02, NFR-004-01):
// the administrator always may (FR-009-13), a student only with an officer role in that club (FR-009-12).
// ClubController and EventController both use it, so the rule can't drift apart between them.
@Component
public class ClubPermissions {
    private final StudentRepository studentRepository;
    private final MemberRepository memberRepository;

    public ClubPermissions(StudentRepository studentRepository, MemberRepository memberRepository) { // Spring passes both in automatically
        this.studentRepository = studentRepository;
        this.memberRepository = memberRepository;
    }

    /**
     * Returns the Student behind the signed-in user, or nothing for the administrator, a signed-out visitor,
     * or a test user that isn't saved in the database.
     *
     * @param principal the signed-in user, may be null
     * @return the student, if there is one
     */
    public Optional<Student> studentOf(ClubHubPrincipal principal) {
        if (principal == null || principal.getStudentId() == null) {
            return Optional.empty();
        }
        return studentRepository.findById(principal.getStudentId());
    }

    /**
     * True if the signed-in user may manage this club: the administrator, or a member whose role is an officer role.
     *
     * @param club      the club being managed
     * @param principal the signed-in user, may be null
     * @return whether officer actions are allowed
     */
    public boolean canManage(Club club, ClubHubPrincipal principal) {
        if (principal != null && principal.isAdmin()) {
            return true;
        }
        return studentOf(principal)
                .flatMap(student -> memberRepository.findByStudentAndClub(student, club))
                .map(member -> member.getRole().isOfficer())
                .orElse(false);
    }

    /**
     * Refuses the request with HTTP 403 unless the signed-in user may manage this club. Called first by every
     * officer-only action, so hiding a button is never what protects it (NFR-004-01).
     *
     * @param club      the club being managed
     * @param principal the signed-in user, may be null
     * @param message   why the request is refused, never shown with technical details (NFR-006-03)
     */
    public void requireManager(Club club, ClubHubPrincipal principal, String message) {
        if (!canManage(club, principal)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    /**
    * Checks whether a user is allowed to view a club.
    *
    * Approved clubs are visible to everyone.
    * Pending and rejected clubs are only visible to their founder
    * and administrators.
    */
    public boolean canView(Club club, ClubHubPrincipal principal) {

        // Approved clubs are publicly visible.
        if (club.getStatus() == ClubStatus.APPROVED) {
            return true;
        }

        // Pending/rejected clubs require a signed-in founder or admin.
        if (principal == null) {
            return false;
        }

        // Administrators can view clubs regardless of their status.
        if (principal.isAdmin()) {
            return true;
        }

        // Check whether the signed-in student is the club's founder.
        return principal.getStudentId() != null
            && club.getFounder() != null
            && principal.getStudentId().equals(club.getFounder().getId());
    }

    /**
    * Requires the user to have permission to view a club.
    *
    * Returns 404 rather than 403 so unauthorized users cannot determine
    * whether a pending or rejected club exists.
    */
    public void requireViewer(Club club, ClubHubPrincipal principal) {
        if (!canView(club, principal)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found");
        }
    }
}
