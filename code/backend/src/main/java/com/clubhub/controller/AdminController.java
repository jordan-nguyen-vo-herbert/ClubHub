package com.clubhub.controller;

import com.clubhub.dto.ClubReviewResponse;
import com.clubhub.dto.FeedbackResponse;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.ClubStatus;
import com.clubhub.entities.Event;
import com.clubhub.entities.Feedback;
import com.clubhub.entities.Member;
import com.clubhub.entities.PictureOwner;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.FeedbackRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.service.NotificationService;
import com.clubhub.service.PictureService;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// The administrator's actions, FR-009.1 (specs/features/roles-and-approval/)
// Every URL here starts with /admin, which SecurityConfig refuses for anyone but ROLE_ADMIN (NFR-009-01),
// so no method below has to check who is signed in. The pages (admin/clubs.html, admin/feedback.html) are FR-009.2
@Controller // Tells Spring that this handles the administrator's requests and returns Thymeleaf pages
@RequestMapping("/admin")
public class AdminController {
    // Longest rejection reason the database column holds, Club.rejectionReason is @Column(length = 500) (FR-009-05)
    public static final int MAX_REASON_LENGTH = 500;

    private final ClubRepository clubRepository;
    private final MemberRepository memberRepository;
    private final MembershipRequestRepository membershipRequestRepository;
    private final EventRepository eventRepository;
    private final AttendanceRepository attendanceRepository;
    private final FeedbackRepository feedbackRepository;
    // In-app notifications for founders and members (FR-005-02, FR-005-03, FR-005-05)
    private final NotificationService notificationService;
    // The club's picture, deleted along with the club
    private final PictureService pictureService;

    public AdminController(ClubRepository clubRepository, MemberRepository memberRepository,
            MembershipRequestRepository membershipRequestRepository, EventRepository eventRepository,
            AttendanceRepository attendanceRepository, FeedbackRepository feedbackRepository,
            NotificationService notificationService, PictureService pictureService) { // Spring passes all of these in automatically
        this.clubRepository = clubRepository;
        this.memberRepository = memberRepository;
        this.membershipRequestRepository = membershipRequestRepository;
        this.eventRepository = eventRepository;
        this.attendanceRepository = attendanceRepository;
        this.feedbackRepository = feedbackRepository;
        this.notificationService = notificationService;
        this.pictureService = pictureService;
    }

    // The review list, all clubs or one status (FR-009-03), e.g. /admin/clubs?status=PENDING
    // A status that isn't one of the three never reaches here: Spring answers 400 (FR-006-05)
    @GetMapping("/clubs")
    public String clubList(@RequestParam(required = false) ClubStatus status, Model model) {
        List<Club> found = (status == null) ? allClubsPendingFirst() : clubRepository.findByStatusOrderBySubmittedAtAsc(status);
        List<ClubReviewResponse> clubs = new ArrayList<>();
        for (Club club : found) {
            clubs.add(toReviewResponse(club)); // convert each Club to a DTO (no Student entities/passwords)
        }
        model.addAttribute("clubs", clubs); // available in the template as ${clubs}
        model.addAttribute("selectedStatus", status); // null when showing every status
        model.addAttribute("statusOptions", ClubStatus.values()); // for the status filter
        return "admin/clubs"; // renders templates/admin/clubs.html (FR-009.2)
    }

    // Every club, pending ones first and oldest first, so the longest-waiting request is on top,
    // then the reviewed ones, newest first. A club saved before FR-002.6 has no submission time and counts as oldest
    private List<Club> allClubsPendingFirst() {
        Comparator<Instant> oldestFirst = Comparator.nullsFirst(Comparator.naturalOrder());
        List<Club> pending = new ArrayList<>();
        List<Club> reviewed = new ArrayList<>();
        for (Club club : clubRepository.findAll()) {
            (club.isPending() ? pending : reviewed).add(club);
        }
        pending.sort(Comparator.comparing(Club::getSubmittedAt, oldestFirst));
        reviewed.sort(Comparator.comparing(Club::getSubmittedAt, oldestFirst).reversed());
        pending.addAll(reviewed);
        return pending;
    }

    // Copies a Club into what the review page shows, with only the founder's name and email
    private ClubReviewResponse toReviewResponse(Club club) {
        String founderName = club.getFounder() == null ? null
                : club.getFounder().getFirstName() + " " + club.getFounder().getLastName();
        String founderEmail = club.getFounder() == null ? null : club.getFounder().getEmail();
        return new ClubReviewResponse(club.getClubID(), club.getClubName(), club.getAreaOfInterest(), club.getDescription(),
                club.getMeetingInfo(), club.getFacultyAdvisor(), club.getContactEmail(), club.getSubmittedAt(), club.getStatus(),
                club.getRejectionReason(), club.getReviewedAt(), founderName, founderEmail, club.getMembers().size());
    }

    @PostMapping("/clubs/{clubID}/approve") // POST: the administrator clicks "Approve"
    public String approveClub(@PathVariable Long clubID, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        if (!club.isPending()) { // only a pending club can be reviewed (FR-009-06)
            redirectAttributes.addFlashAttribute("error", club.getClubName() + " was already reviewed.");
            return "redirect:/admin/clubs";
        }
        club.approve(); // now visible to every student (FR-009-04)
        clubRepository.save(club);
        notificationService.clubApproved(club); // the founder hears about it (FR-005-02)
        redirectAttributes.addFlashAttribute("success", "Approved " + club.getClubName() + ".");
        return "redirect:/admin/clubs"; // back to the list, so a refresh can't approve twice
    }

    @PostMapping("/clubs/{clubID}/reject") // POST: the administrator clicks "Reject" with a reason
    public String rejectClub(@PathVariable Long clubID, @RequestParam(required = false) String reason,
            RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        if (!club.isPending()) { // only a pending club can be reviewed (FR-009-06)
            redirectAttributes.addFlashAttribute("error", club.getClubName() + " was already reviewed.");
            return "redirect:/admin/clubs";
        }
        String trimmedReason = reason == null ? "" : reason.trim();
        if (trimmedReason.isEmpty()) {
            return rejectError(clubID, reason, "Enter a reason for rejecting this club.", redirectAttributes);
        }
        if (trimmedReason.length() > MAX_REASON_LENGTH) {
            return rejectError(clubID, reason, "Keep the reason to " + MAX_REASON_LENGTH + " characters or fewer.", redirectAttributes);
        }
        club.reject(trimmedReason); // the founder sees the reason on My Club Requests (FR-009-05)
        clubRepository.save(club);
        notificationService.clubRejected(club); // and gets a notification with the reason (FR-005-02)
        redirectAttributes.addFlashAttribute("success", "Rejected " + club.getClubName() + ".");
        return "redirect:/admin/clubs";
    }

    // Sends the administrator back to the list with the error, which club it was for, and what they typed,
    // so the page can show the error next to that club's reason field
    private String rejectError(Long clubID, String reason, String message, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", message);
        redirectAttributes.addFlashAttribute("rejectClubID", clubID);
        redirectAttributes.addFlashAttribute("reason", reason);
        return "redirect:/admin/clubs";
    }

    // Deletes the club with everything that points at it, in one transaction so it's all or nothing (FR-009-10):
    // attendance on its events, its events, its join requests, then the club, whose members go with it (cascade).
    // The students themselves are kept
    @Transactional
    @PostMapping("/clubs/{clubID}/delete") // POST: the administrator clicks "Delete"
    public String deleteClub(@PathVariable Long clubID, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        // Notify the members first, while they can still be found. Notifications keep only text, so they don't stop
        // the delete, and they roll back with it if the delete fails (FR-005-03, NFR-005-03)
        notificationService.clubDeleted(club);
        List<Event> events = eventRepository.findByClub(club);
        if (!events.isEmpty()) {
            attendanceRepository.deleteByEventIn(events);
            eventRepository.deleteAll(events);
        }
        membershipRequestRepository.deleteByClub(club);
        // Pictures point at their club by ID only, with no foreign key, so the database wouldn't remove it for us
        pictureService.remove(PictureOwner.CLUB, clubID);
        clubRepository.delete(club);
        redirectAttributes.addFlashAttribute("success", "Deleted " + club.getClubName() + ".");
        return "redirect:/admin/clubs";
    }

    /**
     * Changes a member's role in a club (FR-009-11). A club always has exactly one President: making someone President
     * makes the previous President a Vice President, and the President's own role can't be changed to anything else,
     * because that would leave the club without one.
     *
     * @param clubID             the club
     * @param memberID           the membership whose role changes (Member's ID, not the student's)
     * @param role               the new role's name, e.g. VICEPRESIDENT
     * @param redirectAttributes the result message for the member management page
     * @return a redirect to the club's member management page
     */
    @Transactional
    @PostMapping("/clubs/{clubID}/members/{memberID}/role") // POST: the administrator picks a role and saves
    public String changeRole(@PathVariable Long clubID, @PathVariable Long memberID,
            @RequestParam(required = false) String role, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        Member member = memberRepository.findById(memberID)
                .filter(found -> found.getClub().getClubID().equals(clubID)) // the membership must belong to this club
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found in this club"));
        String membersPage = "redirect:/clubs/" + clubID + "/members";

        ClubRole newRole = parseRole(role);
        if (newRole == null) {
            redirectAttributes.addFlashAttribute("error", "Choose a role from the list.");
            return membersPage;
        }
        if (member.getRole() == ClubRole.PRESIDENT && newRole != ClubRole.PRESIDENT) {
            redirectAttributes.addFlashAttribute("error", "A club needs a President. Make another member President first.");
            return membersPage;
        }
        if (newRole == ClubRole.PRESIDENT) {
            for (Member other : memberRepository.findByClub(club)) {
                if (other.getRole() == ClubRole.PRESIDENT && !other.getMemberID().equals(memberID)) {
                    other.changeRole(ClubRole.VICEPRESIDENT); // the previous President steps down
                    memberRepository.save(other);
                    notificationService.roleChanged(club, other); // and is told so (FR-005-05)
                }
            }
        }
        boolean changed = member.getRole() != newRole;
        member.changeRole(newRole);
        memberRepository.save(member);
        if (changed) { // no notification when the role stays the same
            notificationService.roleChanged(club, member); // FR-005-05
        }
        redirectAttributes.addFlashAttribute("success", member.getStudent().getFirstName() + " "
                + member.getStudent().getLastName() + " is now " + newRole.getRole() + ".");
        return membersPage;
    }

    // The role named in the form, or null if it's missing or not one of the five, e.g. role=OWNER
    private static ClubRole parseRole(String role) {
        if (role == null) {
            return null;
        }
        try {
            return ClubRole.valueOf(role.trim());
        } catch (IllegalArgumentException notARole) {
            return null;
        }
    }

    // All feedback from FR-008, newest first (FR-009-14), with only each sender's name and email
    @GetMapping("/feedback")
    public String feedbackList(Model model) {
        List<FeedbackResponse> feedback = new ArrayList<>();
        for (Feedback item : feedbackRepository.findAllByOrderBySubmittedAtDesc()) {
            feedback.add(new FeedbackResponse(item.getId(), item.getCategory(), item.getMessage(),
                    item.getSubmitter().getFirstName() + " " + item.getSubmitter().getLastName(),
                    item.getSubmitter().getEmail(), item.getSubmittedAt()));
        }
        model.addAttribute("feedback", feedback); // available in the template as ${feedback}
        return "admin/feedback"; // renders templates/admin/feedback.html (FR-009.2)
    }

    // No match -> HTTP 404, Spring shows templates/error/404.html
    private Club findClub(Long clubID) {
        return clubRepository.findById(clubID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
    }
}
