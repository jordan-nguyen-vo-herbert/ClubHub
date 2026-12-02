package com.clubhub.RoleTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.dto.ClubResponse;
import com.clubhub.dto.ClubReviewResponse;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.ClubStatus;
import com.clubhub.entities.Student;
import com.clubhub.repository.AdministratorRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.AdminPrincipal;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.MissingTemplateStubs;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * White-box tests for club approval, FR-009.1 (#62): FR-009-03 to FR-009-09 and NFR-009-01 in
 * specs/features/roles-and-approval/requirements.md. The admin review page itself is FR-009.2, so it is stood in for
 * by MissingTemplateStubs and these tests check its view name and model.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
@Import(MissingTemplateStubs.class)
public class ClubApprovalTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private MembershipRequestRepository membershipRequestRepository;

    @Autowired
    private AdministratorRepository administratorRepository;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    // A pending club registration, saved the way ClubController saves one: the founder is its President
    private Club pendingClub(String name, Student founder) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club for testing approval", null, null,
                "club.contact@wsu.edu", founder);
        club.addMember(founder, ClubRole.PRESIDENT);
        return clubRepository.save(club);
    }

    // Signs the request in as the real administrator account that AdminAccountSetup created
    private RequestPostProcessor admin() {
        return user(new AdminPrincipal(administratorRepository.findByUsername("admin").orElseThrow()));
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    /**
     * Scenario: Administrator approves a pending club. It's approved and visible to every student.
     */
    @Test
    public void administratorApprovesAPendingClub() throws Exception {
        Student founder = saveStudent(butch);
        Student other = saveStudent(priya);
        Club club = pendingClub("Approval Chess Club", founder);

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/approve").with(csrf()).with(admin()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("success", "Approved Approval Chess Club."));

        Club approved = clubRepository.findById(club.getClubID()).orElseThrow();
        assertThat(approved.getStatus()).isEqualTo(ClubStatus.APPROVED);
        assertThat(approved.getReviewedAt()).isNotNull();

        mockMvc.perform(get("/clubs/" + club.getClubID()).with(as(other)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/clubs/search/filter").param("keyword", "Approval Chess").with(as(other)))
                .andExpect(content().string(containsString("Approval Chess Club")));
    }

    /**
     * Scenario: Administrator rejects a club with a reason. The reason is saved for the submitter,
     * who gets it on My Club Requests.
     */
    @Test
    public void administratorRejectsAClubWithAReason() throws Exception {
        Student founder = saveStudent(butch);
        Club club = pendingClub("Rejected Club", founder);

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf()).with(admin())
                        .param("reason", "  A club with the same purpose already exists.  "))
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("success", "Rejected Rejected Club."));

        Club rejected = clubRepository.findById(club.getClubID()).orElseThrow();
        assertThat(rejected.getStatus()).isEqualTo(ClubStatus.REJECTED);
        assertThat(rejected.getRejectionReason()).isEqualTo("A club with the same purpose already exists.");

        @SuppressWarnings("unchecked")
        List<ClubResponse> mine = (List<ClubResponse>) mockMvc.perform(get("/clubs/mine").with(as(founder)))
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("clubs");
        assertThat(mine).extracting(ClubResponse::rejectionReason)
                .containsExactly("A club with the same purpose already exists.");
    }

    /**
     * Scenario: Rejection needs a reason. A blank or too-long reason leaves the club pending,
     * and the error comes back with the club and what was typed.
     */
    @Test
    public void rejectionWithoutAValidReasonIsRefused() throws Exception {
        Club club = pendingClub("Needs A Reason Club", saveStudent(butch));

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf()).with(admin()).param("reason", "   "))
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("error", "Enter a reason for rejecting this club."))
                .andExpect(flash().attribute("rejectClubID", club.getClubID()));

        String tooLong = "x".repeat(501);
        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf()).with(admin()).param("reason", tooLong))
                .andExpect(flash().attribute("error", "Keep the reason to 500 characters or fewer."))
                .andExpect(flash().attribute("reason", tooLong));

        assertThat(clubRepository.findById(club.getClubID()).orElseThrow().getStatus()).isEqualTo(ClubStatus.PENDING);
    }

    /**
     * Scenario: A reviewed club can't be reviewed again (FR-009-06).
     */
    @Test
    public void reviewedClubCantBeReviewedAgain() throws Exception {
        Club club = pendingClub("Already Reviewed Club", saveStudent(butch));
        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/approve").with(csrf()).with(admin()));

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf()).with(admin()).param("reason", "Changed my mind"))
                .andExpect(flash().attribute("error", "Already Reviewed Club was already reviewed."));
        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/approve").with(csrf()).with(admin()))
                .andExpect(flash().attribute("error", "Already Reviewed Club was already reviewed."));

        assertThat(clubRepository.findById(club.getClubID()).orElseThrow().getStatus()).isEqualTo(ClubStatus.APPROVED);
    }

    /**
     * Scenario: Pending club hidden from other students. Its founder and the administrator still see it,
     * and a rejected club is hidden the same way (FR-009-07).
     */
    @Test
    public void pendingClubIsHiddenFromOtherStudents() throws Exception {
        Student founder = saveStudent(butch);
        Student other = saveStudent(priya);
        Club club = pendingClub("Hidden Pending Club", founder);
        String page = "/clubs/" + club.getClubID();

        mockMvc.perform(get(page).with(as(other)))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Hidden Pending Club"))));
        mockMvc.perform(get(page).with(as(founder))).andExpect(status().isOk());
        mockMvc.perform(get(page).with(admin())).andExpect(status().isOk());

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf()).with(admin()).param("reason", "Not now"));
        mockMvc.perform(get(page).with(as(other))).andExpect(status().isNotFound());
        mockMvc.perform(get(page).with(as(founder))).andExpect(status().isOk());
    }

    /**
     * Scenario: Pending clubs excluded from search, and so are rejected ones (FR-009-08).
     */
    @Test
    public void pendingAndRejectedClubsAreNotInSearchResults() throws Exception {
        Student founder = saveStudent(butch);
        Student other = saveStudent(priya);
        pendingClub("Zebra Pending Club", founder);
        Club rejected = pendingClub("Zebra Rejected Club", founder);
        Club approved = pendingClub("Zebra Approved Club", founder);
        mockMvc.perform(post("/admin/clubs/" + rejected.getClubID() + "/reject").with(csrf()).with(admin()).param("reason", "No"));
        mockMvc.perform(post("/admin/clubs/" + approved.getClubID() + "/approve").with(csrf()).with(admin()));

        mockMvc.perform(get("/clubs/search/filter").param("keyword", "Zebra").with(as(other)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zebra Approved Club")))
                .andExpect(content().string(not(containsString("Zebra Pending Club"))))
                .andExpect(content().string(not(containsString("Zebra Rejected Club"))));
    }

    /**
     * FR-009-09: a join request to a club that isn't approved is "not found", and nothing is saved.
     */
    @Test
    public void studentCantRequestToJoinAPendingClub() throws Exception {
        Club club = pendingClub("No Requests Yet Club", saveStudent(butch));
        Student other = saveStudent(priya);
        long requestsBefore = membershipRequestRepository.count();

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/request").with(csrf()).with(as(other)))
                .andExpect(status().isNotFound());

        assertThat(membershipRequestRepository.count()).isEqualTo(requestsBefore);
    }

    /**
     * FR-009-03: the review list shows pending clubs first, oldest first, with each founder's name and email,
     * and can be filtered to one status.
     */
    @Test
    public void reviewListShowsPendingClubsFirstAndFilters() throws Exception {
        Student founder = saveStudent(butch);
        Club older = pendingClub("Older Pending Club", founder);
        Thread.sleep(5); // a later submission time for the next club
        Club newer = pendingClub("Newer Pending Club", founder);
        Club approved = pendingClub("Already Approved Club", founder);
        mockMvc.perform(post("/admin/clubs/" + approved.getClubID() + "/approve").with(csrf()).with(admin()));

        @SuppressWarnings("unchecked")
        List<ClubReviewResponse> all = (List<ClubReviewResponse>) mockMvc.perform(get("/admin/clubs").with(admin()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/clubs"))
                .andExpect(model().attribute("selectedStatus", (Object) null))
                .andExpect(model().attributeExists("statusOptions"))
                .andReturn().getModelAndView().getModel().get("clubs");
        List<Long> ids = all.stream().map(ClubReviewResponse::clubID).toList();
        assertThat(ids.indexOf(older.getClubID())).isLessThan(ids.indexOf(newer.getClubID()));
        assertThat(ids.indexOf(newer.getClubID())).isLessThan(ids.indexOf(approved.getClubID()));
        ClubReviewResponse first = all.stream().filter(c -> c.clubID().equals(older.getClubID())).findFirst().orElseThrow();
        assertThat(first.founderName()).isEqualTo(butch.firstName() + " " + butch.lastName());
        assertThat(first.founderEmail()).isEqualTo(butch.email());
        assertThat(first.memberCount()).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<ClubReviewResponse> approvedOnly = (List<ClubReviewResponse>) mockMvc
                .perform(get("/admin/clubs").param("status", "APPROVED").with(admin()))
                .andExpect(model().attribute("selectedStatus", ClubStatus.APPROVED))
                .andReturn().getModelAndView().getModel().get("clubs");
        assertThat(approvedOnly).extracting(ClubReviewResponse::status).containsOnly(ClubStatus.APPROVED);
        assertThat(approvedOnly).extracting(ClubReviewResponse::clubID).contains(approved.getClubID());
    }

    /**
     * Scenario: Students can't use administrator pages. Every /admin/ URL is refused with 403 and nothing changes
     * (NFR-009-01); a signed-out visitor is sent to sign in.
     */
    @Test
    public void studentsAreRefusedEveryAdministratorUrl() throws Exception {
        Student founder = saveStudent(butch);
        Club club = pendingClub("Protected Club", founder);
        String base = "/admin/clubs/" + club.getClubID();

        mockMvc.perform(get("/admin/clubs").with(as(founder))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/feedback").with(as(founder))).andExpect(status().isForbidden());
        mockMvc.perform(post(base + "/approve").with(csrf()).with(as(founder))).andExpect(status().isForbidden());
        mockMvc.perform(post(base + "/reject").with(csrf()).with(as(founder)).param("reason", "x")).andExpect(status().isForbidden());
        mockMvc.perform(post(base + "/delete").with(csrf()).with(as(founder))).andExpect(status().isForbidden());
        Long memberID = club.getMembers().get(0).getMemberID();
        mockMvc.perform(post(base + "/members/" + memberID + "/role").with(csrf()).with(as(founder)).param("role", "TREASURER"))
                .andExpect(status().isForbidden());

        Club unchanged = clubRepository.findById(club.getClubID()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo(ClubStatus.PENDING);
        assertThat(unchanged.getMembers().get(0).getRole()).isEqualTo(ClubRole.PRESIDENT);

        mockMvc.perform(get("/admin/clubs"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
