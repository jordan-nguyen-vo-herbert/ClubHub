package com.clubhub.controller;

import com.clubhub.dto.EventResponse;
import com.clubhub.dto.MyClubResponse;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.ClubStatus;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;
import com.clubhub.service.MembershipService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// My Clubs, FR-011 (specs/features/my-clubs/): every club the signed-in student belongs to, leaving a club,
// and handing over the presidency. SecurityConfig lets only students in, so the administrator gets 403 (NFR-011-04).
// Whose membership changes always comes from the sign-in, never from the form or the URL (NFR-011-02)
@Controller // Tells Spring that this handles My Clubs requests and returns Thymeleaf pages
public class MyClubsController {
    // "Today" in Pullman: the deployed server's clock may run on UTC, where the date changes at 4 p.m. here (FR-011-04)
    private static final ZoneId PULLMAN = ZoneId.of("America/Los_Angeles");
    private static final String BACK_TO_MY_CLUBS = "redirect:/my-clubs";

    private final ClubRepository clubRepository;
    private final MemberRepository memberRepository;
    private final EventRepository eventRepository;
    private final StudentRepository studentRepository;
    private final ClubPermissions clubPermissions;
    private final MembershipService membershipService;

    public MyClubsController(ClubRepository clubRepository, MemberRepository memberRepository,
            EventRepository eventRepository, StudentRepository studentRepository, ClubPermissions clubPermissions,
            MembershipService membershipService) { // Spring passes each one in automatically
        this.clubRepository = clubRepository;
        this.memberRepository = memberRepository;
        this.eventRepository = eventRepository;
        this.studentRepository = studentRepository;
        this.clubPermissions = clubPermissions;
        this.membershipService = membershipService;
    }

    // GET: a tile for each approved club the student belongs to, sorted by name (FR-011-01 to FR-011-05)
    @GetMapping("/my-clubs")
    public String myClubs(@AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        Student student = signedInStudent(principal);
        LocalDate today = LocalDate.now(PULLMAN);
        List<MyClubResponse> clubs = new ArrayList<>();
        for (Member membership : memberRepository.findByStudent(student)) {
            Club club = membership.getClub();
            if (club.getStatus() != ClubStatus.APPROVED) {
                continue; // a pending or rejected club isn't running, My Club Requests shows it instead
            }
            List<EventResponse> upcomingEvents = new ArrayList<>();
            for (Event event : eventRepository
                    .findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(club, today)) {
                upcomingEvents.add(EventResponse.from(event));
            }
            clubs.add(MyClubResponse.from(membership, memberRepository.countMembersByClub(club.getClubID()),
                    upcomingEvents));
        }
        clubs.sort(Comparator.comparing(MyClubResponse::clubName, String.CASE_INSENSITIVE_ORDER));
        model.addAttribute("clubs", clubs); // available in the template as ${clubs}
        return "myClubsDashboard"; // renders templates/myClubsDashboard.html, myClubs.html is My Club Requests
    }

    // POST: the student clicks "Leave club" and confirms (FR-011-06, FR-011-07)
    @PostMapping("/clubs/{clubID}/leave")
    public String leave(@PathVariable Long clubID, @AuthenticationPrincipal ClubHubPrincipal principal,
            RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        Member membership = memberRepository.findByStudentAndClub(signedInStudent(principal), club)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "You are not a member of this club"));
        // A club always has a President (NFR-011-03), so the President hands the office over first
        if (membership.getRole() == ClubRole.PRESIDENT) {
            redirectAttributes.addFlashAttribute("error",
                    "Make another member President before you leave " + club.getClubName() + ".");
            return BACK_TO_MY_CLUBS;
        }
        // Off the club's list as well as out of the database: Club.members cascades, so a deleted membership still
        // on a loaded list would be saved again
        club.removeMember(membership);
        memberRepository.delete(membership);
        // No notification: no one removed them, so "You were removed from" would be wrong (FR-011-06)
        redirectAttributes.addFlashAttribute("success", "You left " + club.getClubName() + ".");
        return BACK_TO_MY_CLUBS;
    }

    // POST: the President types another member's WSU ID and clicks "Make President" (FR-011-08, FR-011-09)
    // Checked in the order design.md gives: the club exists (404), the student is its President (403), then the WSU ID
    @PostMapping("/clubs/{clubID}/transfer")
    public String transfer(@PathVariable Long clubID, @RequestParam(required = false) String studentNumber,
            @AuthenticationPrincipal ClubHubPrincipal principal, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        Student president = signedInStudent(principal);
        boolean isPresident = memberRepository.findByStudentAndClub(president, club)
                .map(membership -> membership.getRole() == ClubRole.PRESIDENT)
                .orElse(false);
        if (!isPresident) { // checked on the server, hiding the form is never what protects it (NFR-011-01)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the President can hand over the presidency");
        }
        if (studentNumber == null || studentNumber.isBlank()) {
            return transferError(clubID, studentNumber, "Please enter a WSU ID.", redirectAttributes);
        }
        Student newPresident = studentRepository.findByStudentNumber(studentNumber.trim()).orElse(null);
        if (newPresident == null) {
            return transferError(clubID, studentNumber, "No student found with that WSU ID.", redirectAttributes);
        }
        Member membership = memberRepository.findByStudentAndClub(newPresident, club).orElse(null);
        if (membership == null) {
            return transferError(clubID, studentNumber,
                    "This student is not a member of " + club.getClubName() + ".", redirectAttributes);
        }
        if (newPresident.getId().equals(president.getId())) {
            return transferError(clubID, studentNumber,
                    "You are already the President of " + club.getClubName() + ".", redirectAttributes);
        }
        membershipService.makePresident(club, membership); // the old President becomes Vice President, both notified
        redirectAttributes.addFlashAttribute("success", newPresident.getFirstName() + " " + newPresident.getLastName()
                + " is now President of " + club.getClubName() + ". You are now Vice President.");
        return BACK_TO_MY_CLUBS;
    }

    // A refused handover: the error goes on that club's tile, with what the President typed still in the field,
    // like the add-member form (FR-004.2)
    private static String transferError(Long clubID, String studentNumber, String message,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("transferError", message);
        redirectAttributes.addFlashAttribute("transferClubID", clubID); // which tile the error belongs to
        redirectAttributes.addFlashAttribute("studentNumber", studentNumber);
        return BACK_TO_MY_CLUBS;
    }

    // No match -> HTTP 404, Spring shows templates/error/404.html
    private Club findClub(Long clubID) {
        return clubRepository.findById(clubID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
    }

    // SecurityConfig already turned away everyone but students, so this only fails for a student with no saved profile
    private Student signedInStudent(ClubHubPrincipal principal) {
        return clubPermissions.studentOf(principal)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No profile for the signed-in student"));
    }
}
