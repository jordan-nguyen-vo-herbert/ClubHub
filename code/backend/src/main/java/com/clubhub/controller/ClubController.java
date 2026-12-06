package com.clubhub.controller;

import com.clubhub.dto.ClubForm;
import com.clubhub.dto.ClubResponse;
import com.clubhub.dto.JoinRequestResponse;
import com.clubhub.dto.JoinedClubResponse;
import com.clubhub.dto.MemberResponse;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.ClubStatus;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student; // for the founder, the signed-in student
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;
import com.clubhub.service.NotificationService;
import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.RequestStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;

// /clubs/{clubID}
@Controller // Tells Spring that this handles club-related requests and returns Thymeleaf pages
public class ClubController {
    private final ClubRepository clubRepository;
    private final StudentRepository studentRepository; // to look up a club's founder by WSU ID
    private final MemberRepository memberRepository;
    private final MembershipRequestRepository membershipRequestRepository;
    // The one officer-or-administrator check, shared with EventController (NFR-009-02)
    private final ClubPermissions clubPermissions;
    // In-app notifications for join requests and membership changes (FR-005-04, FR-005-05)
    private final NotificationService notificationService;

    public ClubController(ClubRepository clubRepository, StudentRepository studentRepository, MemberRepository memberRepository,
            MembershipRequestRepository membershipRequestRepository, ClubPermissions clubPermissions,
            NotificationService notificationService) { // Spring passes all of these in automatically
        this.clubRepository = clubRepository;
        this.studentRepository = studentRepository;
        this.memberRepository = memberRepository;
        this.membershipRequestRepository = membershipRequestRepository;
        this.clubPermissions = clubPermissions;
        this.notificationService = notificationService;
    }

    // Dropdown options for the club form and the area search, available in the template as ${areaOptions}
    // Spring runs this before every request in this controller, so the list is there even when a form is shown again with errors
    @ModelAttribute("areaOptions")
    public AreaOfInterest[] areaOptions() {
        return AreaOfInterest.values(); // every area, in the order they're declared in the enum
    }

    // tells Springboot that this is the method associated with GET request
    @GetMapping("/clubs/{clubID}")
    public String clubPage(@PathVariable Long clubID, @AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        // No match -> HTTP 404, Spring shows templates/error/404.html
        Club match = findVisibleClub(clubID, principal); // a pending or rejected club is a 404 for other students too (FR-009-07)
        model.addAttribute("club", toClubResponse(match)); // available in the template as ${club}

        // Where the signed-in user stands with this club, so club.html shows the right button (FR-004.2):
        // "Request to Join" for a non-member, "Request sent" while a request is pending, "Manage members" for officers
        boolean isAdmin = principal != null && principal.isAdmin();
        boolean isMember = false;
        boolean isOfficer = clubPermissions.canManage(match, principal); // the same check the member actions use (NFR-009-02)
        boolean hasPendingRequest = false;
        // A test user from @WithMockStudent has no database ID, so it counts as a non-member
        Optional<Student> viewer = clubPermissions.studentOf(principal);
        if (viewer.isPresent()) {
            isMember = memberRepository.findByStudentAndClub(viewer.get(), match).isPresent();
            hasPendingRequest = membershipRequestRepository
                    .findByStudentAndClubAndStatus(viewer.get(), match, RequestStatus.PENDING).isPresent();
        }
        // The administrator can't join clubs, so isMember is true for them too: club.html then shows "Manage members"
        // and hides "Request to Join" without a template change (FR-009-15)
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("isMember", isMember || isAdmin);
        model.addAttribute("isOfficer", isOfficer);
        model.addAttribute("hasPendingRequest", hasPendingRequest);
        return "club"; // renders templates/club.html
    }

    /**
     * Finds a club the signed-in user may see. Everyone sees an approved club; a pending or rejected club is only shown
     * to its founder and the administrator, and is "not found" for everyone else, like a club that doesn't exist (FR-009-07).
     *
     * @param clubID    the club's database ID from the URL
     * @param principal the signed-in user, may be null
     * @return the club
     */
    private Club findVisibleClub(Long clubID, ClubHubPrincipal principal) {
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Club not found"));
        clubPermissions.requireViewer(club, principal);

        return club;
    }

    // Copies a Club entity into the DTO, shared by the club page and ClubSearch
    private ClubResponse toClubResponse(Club club) {
        // copy each membership into a DTO, so the template never sees the Student entity (password)
        List<MemberResponse> members = new ArrayList<>();
        for (Member m : club.getMembers()) {
            members.add(new MemberResponse(m.getStudent().getId(), m.getStudent().getFirstName(),
                    m.getStudent().getLastName(), club.getClubID(), m.getRole()));
        }
        return new ClubResponse(club.getClubID(), club.getClubName(), club.getAreaOfInterest(),
                club.getDescription(), club.getMeetingInfo(), club.getFacultyAdvisor(), club.getContactEmail(),
                club.getSubmittedAt(), club.getStatus(), members, club.getRejectionReason());
    }

    /**
     * Checks a club registration on the server, so a request that skips the browser's checks is still refused
     * (FR-002.6). Each problem is attached to its own field, so the form shows it next to that field.
     * An area of interest that isn't in the list never reaches this method as a value: Spring records it as a
     * conversion error, whose message is in messages.properties.
     *
     * @param form   what the student submitted
     * @param result where field errors are recorded
     */
    private void checkRegistration(ClubForm form, BindingResult result) {
        String clubName = trimmed(form.getClubName());
        if (clubName.isEmpty()) {
            result.rejectValue("clubName", "required", "Enter a club name");
        } else if (clubRepository.existsByClubNameIgnoreCase(clubName)) {
            result.rejectValue("clubName", "duplicate", "A club with this name already exists");
        }

        if (form.getAreaOfInterest() == null && !result.hasFieldErrors("areaOfInterest")) {
            result.rejectValue("areaOfInterest", "required", "Choose an area of interest from the list");
        }

        if (trimmed(form.getDescription()).isEmpty()) {
            result.rejectValue("description", "required", "Enter a description");
        }

        String contactEmail = trimmed(form.getContactEmail());
        if (contactEmail.isEmpty()) {
            result.rejectValue("contactEmail", "required", "Enter a contact email");
        } else if (!contactEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            result.rejectValue("contactEmail", "invalid", "Enter a valid email, like name@wsu.edu");
        }
    }

    /**
     * Returns the value without surrounding spaces, or an empty string for a missing value.
     *
     * @param value a submitted form value, may be null
     * @return the trimmed value, never null
     */
    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Returns the trimmed value, or null when it is blank, so an optional field left empty is stored as null.
     *
     * @param value a submitted form value, may be null
     * @return the trimmed value, or null
     */
    private static String blankToNull(String value) {
        String trimmedValue = trimmed(value);
        return trimmedValue.isEmpty() ? null : trimmedValue;
    }

    // The Student behind the signed-in user, the only place a founder comes from, never a value the browser sends (NFR-002-01)
    // SecurityConfig already turned signed-out visitors and the administrator away (FR-009-15), so this only fails
    // if the profile is missing: HTTP 403 instead of saving a club without a founder
    private Student signedInStudent(ClubHubPrincipal principal) {
        return clubPermissions.studentOf(principal)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No profile for the signed-in student"));
    }

    // The founding officer on the form, for when it first opens and when it's shown again with errors (FR-002-02)
    private void addFounder(Model model, Student founder) {
        model.addAttribute("founderName", founder.getFirstName() + " " + founder.getLastName());
        model.addAttribute("founderEmail", founder.getEmail());
    }

    @GetMapping("/clubForm")
    public String clubForm(@AuthenticationPrincipal ClubHubPrincipal principal, Model model) { // Spring passes in the signed-in student
        addFounder(model, signedInStudent(principal));
        model.addAttribute("clubForm", new ClubForm());
        return "clubForm";
    }

    @PostMapping("/clubForm")
    public String clubFormSubmit(@ModelAttribute ClubForm newForm, BindingResult result, // result holds form errors, must come right after the form
            @AuthenticationPrincipal ClubHubPrincipal principal, Model model, RedirectAttributes redirectAttributes) {
        Student founder = signedInStudent(principal);
        checkRegistration(newForm, result);
        // Any error (a value Spring couldn't convert, or a check in checkRegistration) -> show the form again with what they typed
        if (result.hasErrors()) {
            addFounder(model, founder);
            return "clubForm";
        }
        Club club = new Club(trimmed(newForm.getClubName()), newForm.getAreaOfInterest(), newForm.getDescription(),
                blankToNull(newForm.getMeetingInfo()), blankToNull(newForm.getFacultyAdvisor()),
                trimmed(newForm.getContactEmail()), founder);
        club.addMember(founder, ClubRole.PRESIDENT); // founder is the first member, saved along with the club (cascade)
        Club saved = clubRepository.save(club); // database assigns the clubID
        redirectAttributes.addFlashAttribute("registered", true); // reaches the next page only, club.html shows the success message (FR-002-05)
        return "redirect:/clubs/" + saved.getClubID(); // browser loads the new club's page, so a refresh can't submit the form again
    }

    // My Club Requests, the clubs the signed-in student founded (FR-002-07)
    @GetMapping("/clubs/mine") // an exact path, so Spring picks this over /clubs/{clubID}
    public String myClubs(@AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        List<Club> found = clubRepository.findByFounderIdOrderByClubIDDesc(signedInStudent(principal).getId()); // only their own (NFR-002-02)
        List<ClubResponse> clubs = new ArrayList<>();
        for (Club club : found) {
            clubs.add(toClubResponse(club)); // convert each Club to a DTO (no Student entities/passwords)
        }
        model.addAttribute("clubs", clubs); // available in the template as ${clubs}
        return "myClubs"; // renders templates/myClubs.html, a plain page that Daniel styles in FR-002.8
    }

    /**
     * My clubs: every club the signed-in student belongs to, with their role and a way to manage the ones
     * they're an officer of, plus the join requests still waiting for an officer.
     * My Club Requests (/clubs/mine) is different: it lists the clubs the student registered.
     */
    @GetMapping("/clubs/joined")
    public String joinedClubs(@AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        Student student = signedInStudent(principal);
        List<JoinedClubResponse> memberships = new ArrayList<>();
        for (Member member : memberRepository.findByStudent(student)) {
            Club club = member.getClub();
            memberships.add(new JoinedClubResponse(club.getClubID(), club.getClubName(), club.getAreaOfInterest(),
                    club.getStatus(), member.getRole(), member.getRole().isOfficer()));
        }
        memberships.sort(Comparator.comparing(JoinedClubResponse::clubName, String.CASE_INSENSITIVE_ORDER));
        List<JoinRequestResponse> pendingRequests = new ArrayList<>();
        for (MembershipRequest request : membershipRequestRepository
                .findByStudentAndStatusOrderByRequestDateDesc(student, RequestStatus.PENDING)) {
            Club club = request.getClub();
            pendingRequests.add(new JoinRequestResponse(club.getClubID(), club.getClubName(), club.getAreaOfInterest(),
                    request.getRequestDate()));
        }
        model.addAttribute("memberships", memberships);
        model.addAttribute("pendingRequests", pendingRequests);
        return "joinedClubs";
    }

    // FR: ClubSearch, lets students search for clubs by name or area of interest

    @GetMapping("/clubs/search") // GET: the search page before any search, so the forms and area dropdown have a page to live on
    public String searchPage() {
        return "clubs"; // renders templates/clubs.html, ${clubs} is missing until the user searches
    }

    @GetMapping("/clubs/search/filter")
    public String searchClubs(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) AreaOfInterest area,
        Model model) {

        // Handle empty keyword
        if (keyword != null && keyword.isBlank()) {
            keyword = null;
        }
        List<Club> found = clubRepository.searchClubs(keyword, area);
        List<ClubResponse> clubs = new ArrayList<>();
        for (Club club : found) {
            clubs.add(toClubResponse(club));
        }

        model.addAttribute("clubs", clubs);

        return "clubs";
    }
    // True if the signed-in user may manage this club: one of its officers, or the administrator (FR-009-12, FR-009-13)
    // ClubPermissions holds the rule, shared with EventController (NFR-009-02). A club that doesn't exist can't be managed
    private boolean canManageClub(Long clubID, ClubHubPrincipal principal) {
        return clubRepository.findById(clubID)
                .map(club -> clubPermissions.canManage(club, principal))
                .orElse(false);
    }
    @GetMapping("/clubs/{clubID}/members")
    public String manageMembers(
        @PathVariable Long clubID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        Model model) {

        if (principal == null) {
            return "redirect:/login";
        }

        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "You are not authorized to manage this club");
        }  

        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Club not found"));

        List<Member> members = memberRepository.findByClub(club);
        // Pending requests go on this page too, so officers handle members and requests in one place (FR-004.2)
        List<MembershipRequest> requests =
            membershipRequestRepository.findByClubAndStatus(club, RequestStatus.PENDING);

        model.addAttribute("club", club);
        model.addAttribute("members", members);
        model.addAttribute("requests", requests);
        // Only the administrator changes roles (FR-009-11), so the page can show the role control to them alone
        model.addAttribute("isAdmin", principal.isAdmin());
        model.addAttribute("roleOptions", ClubRole.values());

        return "clubMembers";
    }
    @PostMapping("/clubs/{clubID}/members")
    public String addMember(
        @PathVariable Long clubID,
        @RequestParam(required = false) String studentNumber,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }
        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to manage this club");
        }
        // Add errors use "addError", not "error", so clubMembers.html shows them next to the WSU ID field,
        // and "studentNumber" sends back what the officer typed so it stays in the field (FR-004.2)
        if (studentNumber == null || studentNumber.isBlank()) {
            return addMemberError(clubID, studentNumber, "Please enter a WSU ID.", redirectAttributes);
        }
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Club not found"));

        Student student = studentRepository.findByStudentNumber(studentNumber.trim())
            .orElse(null);

        if (student == null) {
            return addMemberError(clubID, studentNumber, "No student found with that WSU ID.", redirectAttributes);
        }
        if (memberRepository.findByStudentAndClub(student, club).isPresent()) {
            return addMemberError(clubID, studentNumber, "This student is already a member.", redirectAttributes);
        }
        club.addMember(student, ClubRole.REGULARMEMBER);
        clubRepository.save(club);
        notificationService.memberAdded(club, student); // FR-005-05
        redirectAttributes.addFlashAttribute("success", "Member successfully added!");
        return "redirect:/clubs/" + clubID + "/members";
    }
    // Sends the officer back to the member management page with the error under the WSU ID field
    // and the WSU ID they typed still in it
    private String addMemberError(Long clubID, String studentNumber, String message, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("addError", message);
        redirectAttributes.addFlashAttribute("studentNumber", studentNumber);
        return "redirect:/clubs/" + clubID + "/members";
    }

    @PostMapping("/clubs/{clubID}/manage/remove/{memberID}")
    public String removeMember(
        @PathVariable Long clubID,
        @PathVariable Long memberID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }
        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to manage this club");
        }
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Club not found"));

        Member member = memberRepository.findById(memberID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Member not found"));

        // Make sure the membership belongs to this club
        if (!member.getClub().getClubID().equals(clubID)) {
            throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Member not found in this club");
        }
        memberRepository.delete(member);
        notificationService.memberRemoved(member.getClub(), member.getStudent()); // FR-005-05
        redirectAttributes.addFlashAttribute("success", "Member successfully removed!");
        return "redirect:/clubs/" + clubID + "/members";
    }
    @PostMapping("/clubs/{clubID}/request")
    public String requestToJoin(
        @PathVariable Long clubID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }
        // Only an approved club takes join requests, a pending or rejected one is "not found" (FR-009-09)
        Club club = clubRepository.findById(clubID)
            .filter(found -> found.getStatus() == ClubStatus.APPROVED)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Club not found"));

        // SecurityConfig refuses the administrator here (FR-009-15), so this is always a student
        Student student = signedInStudent(principal);

        // Check whether the student is already a member
        if (memberRepository.findByStudentAndClub(student, club).isPresent()) {
            redirectAttributes.addFlashAttribute(
            "error", "You are already a member of this club.");
            return "redirect:/clubs/" + clubID;
        }
        // Check whether the student already has a pending request
        if (membershipRequestRepository
            .findByStudentAndClubAndStatus(
            student, club, RequestStatus.PENDING).isPresent()) {
            redirectAttributes.addFlashAttribute(
            "error", "You already have a pending request for this club.");
            return "redirect:/clubs/" + clubID;
        }
        // Create and save the request
        MembershipRequest request = new MembershipRequest(student, club);
        membershipRequestRepository.save(request);
        notificationService.joinRequested(club, student); // each officer of the club (FR-005-04)
        redirectAttributes.addFlashAttribute(
        "success", "Your membership request has been submitted!");
        return "redirect:/clubs/" + clubID;
    }
    @GetMapping("/clubs/{clubID}/requests")
    public String viewMembershipRequests(
        @PathVariable Long clubID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        Model model) {

        if (principal == null) {
            return "redirect:/login";
        }
        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "You are not authorized to view membership requests");
        }
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Club not found"));

        List<MembershipRequest> requests =
            membershipRequestRepository.findByClubAndStatus(
            club, RequestStatus.PENDING);
        model.addAttribute("club", club);
        model.addAttribute("requests", requests);

        return "membershipRequests";
    }
    @Transactional
    @PostMapping("/clubs/{clubID}/requests/{requestID}/accept")
    public String acceptRequest(
        @PathVariable Long clubID,
        @PathVariable Long requestID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }
        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "You are not authorized to manage membership requests");
        }
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Club not found"));

        MembershipRequest request = membershipRequestRepository.findById(requestID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Request not found"));

        // Make sure the request belongs to this club
        if (!request.getClub().getClubID().equals(clubID)) {
            throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Request not found in this club");
        }
        // Only pending requests can be accepted
        if (request.getStatus() != RequestStatus.PENDING) {
            redirectAttributes.addFlashAttribute(
            "error", "This request has already been processed.");

            return "redirect:/clubs/" + clubID + "/members"; // the member page lists the requests
        }
        // Make sure the student isn't already a member
        if (memberRepository.findByStudentAndClub(
            request.getStudent(), club).isEmpty()) {

            club.addMember(request.getStudent(), ClubRole.REGULARMEMBER);
            clubRepository.save(club);
        }
        request.accept();
        membershipRequestRepository.save(request);
        notificationService.joinAccepted(club, request.getStudent()); // the student who asked (FR-005-04)
        redirectAttributes.addFlashAttribute(
        "success", "Membership request accepted!");
        return "redirect:/clubs/" + clubID + "/members"; // the member page lists the requests
    }
    @PostMapping("/clubs/{clubID}/requests/{requestID}/reject")
    public String rejectRequest(
        @PathVariable Long clubID,
        @PathVariable Long requestID,
        @AuthenticationPrincipal ClubHubPrincipal principal,
        RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        if (!canManageClub(clubID, principal)) {
            throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "You are not authorized to manage membership requests");
        }

        MembershipRequest request = membershipRequestRepository.findById(requestID)
            .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Request not found"));

        if (!request.getClub().getClubID().equals(clubID)) {
            throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Request not found in this club");
        }

        if (request.getStatus() != RequestStatus.PENDING) {
            redirectAttributes.addFlashAttribute(
            "error", "This request has already been processed.");

            return "redirect:/clubs/" + clubID + "/members"; // the member page lists the requests
        }

        request.reject();
        membershipRequestRepository.save(request);
        notificationService.joinRejected(request.getClub(), request.getStudent()); // the student who asked (FR-005-04)

        redirectAttributes.addFlashAttribute(
        "success", "Membership request rejected.");

        return "redirect:/clubs/" + clubID + "/members"; // the member page lists the requests
    }
}
