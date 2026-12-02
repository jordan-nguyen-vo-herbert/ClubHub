package com.clubhub.RoleTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Feedback;
import com.clubhub.entities.FeedbackCategory;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.FeedbackRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.WithMockAdmin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that the FR-009.2 pages render the real templates (admin/clubs.html, admin/feedback.html, the header and
 * the member page) with the names fixed in specs/features/roles-and-approval/design.md. The FR-009.1 tests stub
 * these templates out, so without this a broken template would only show up in the browser.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class AdminPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Test
    @WithMockAdmin
    public void reviewPageShowsEachClubWithItsActions() throws Exception {
        Student founder = saveStudent("011111111", "butch.cougar@wsu.edu");
        Club pending = saveClub("Pending Chess Club", founder);
        Club rejected = saveClub("Rejected Chess Club", founder);
        rejected.reject("A chess club is already registered.");
        clubRepository.save(rejected);

        String page = page("/admin/clubs");

        assertThat(page).contains("<title>Review Clubs - ClubHub</title>", "Pending Chess Club", "Rejected Chess Club",
                "Butch Cougar", "butch.cougar@wsu.edu", "Reason: <span>A chess club is already registered.</span>");
        assertThat(page).contains("action=\"/admin/clubs/" + pending.getClubID() + "/approve\"",
                "action=\"/admin/clubs/" + pending.getClubID() + "/reject\"",
                "action=\"/admin/clubs/" + pending.getClubID() + "/delete\"");
        assertThat(page).doesNotContain("action=\"/admin/clubs/" + rejected.getClubID() + "/approve\"");
        assertThat(page).containsPattern("<a href=\"/admin/clubs\" class=\"selected\">All</a>");
    }

    @Test
    @WithMockAdmin
    public void statusFilterMarksTheSelectedStatus() throws Exception {
        String page = page("/admin/clubs?status=PENDING");

        assertThat(page).containsPattern("<a href=\"/admin/clubs\\?status=PENDING\"\\s+class=\"selected\">Pending</a>");
        assertThat(page).contains("No clubs to show.");
    }

    @Test
    @WithMockAdmin
    public void refusedRejectionShowsTheErrorNextToThatClub() throws Exception {
        Club club = saveClub("Hiking Club", saveStudent("022222222", "priya.patel@wsu.edu"));

        String page = mockMvc.perform(get("/admin/clubs")
                        .flashAttr("error", "Keep the reason to 500 characters or fewer.")
                        .flashAttr("rejectClubID", club.getClubID())
                        .flashAttr("reason", "Too long"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String card = page.substring(page.indexOf("id=\"club-" + club.getClubID() + "\""));
        assertThat(card).contains("value=\"Too long\"", "Keep the reason to 500 characters or fewer.");
        assertThat(page).doesNotContain("role=\"alert\"");
    }

    @Test
    @WithMockAdmin
    public void feedbackInboxShowsEachMessageWithItsSender() throws Exception {
        Student sender = saveStudent("033333333", "marcus.lee@wsu.edu");
        feedbackRepository.save(new Feedback(FeedbackCategory.BUG_REPORT, "The search page is slow.", sender));

        String page = page("/admin/feedback");

        assertThat(page).contains("<title>Feedback - ClubHub</title>", "Bug report", "The search page is slow.",
                "Marcus Lee",
                "mailto:marcus.lee@wsu.edu");
    }

    @Test
    @WithMockAdmin
    public void administratorHeaderAndMemberPageShowTheAdminControls() throws Exception {
        Student founder = saveStudent("044444444", "ana.garcia@wsu.edu");
        Club club = saveClub("Robotics Club", founder);
        club.approve();
        clubRepository.save(club);

        String page = page("/clubs/" + club.getClubID() + "/members");

        assertThat(page).contains("href=\"/admin/clubs\"", "href=\"/admin/feedback\"", "Signed in as <strong>Administrator</strong>");
        assertThat(page).doesNotContain("href=\"/clubForm\"", "href=\"/clubs/mine\"", "href=\"/feedback\"");
        assertThat(page).contains("action=\"/admin/clubs/" + club.getClubID() + "/members/", "name=\"role\"", "Save role");
    }

    @Test
    @WithMockAdmin
    public void administratorHomePageOnlyLinksToPagesTheAdministratorCanOpen() throws Exception {
        String page = page("/");
        String content = page.substring(page.indexOf("</header>"));

        assertThat(content).contains("href=\"/admin/clubs\"", "href=\"/admin/feedback\"", "href=\"/clubs/search\"");
        assertThat(content).doesNotContain("href=\"/clubForm\"", "href=\"/profile\"", "href=\"/clubs/mine\"",
                "href=\"/feedback\"");
    }

    @Test
    public void officerDoesNotSeeTheRolePickerButSeesSendFeedback() throws Exception {
        Student founder = saveStudent("055555555", "sofia.nguyen@wsu.edu");
        Club club = saveClub("Book Club", founder);
        club.approve();
        clubRepository.save(club);

        String page = mockMvc.perform(get("/clubs/" + club.getClubID() + "/members").with(user(new StudentPrincipal(founder))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).doesNotContain("Save role", "href=\"/admin/clubs\"");
        assertThat(page).contains("href=\"/feedback\"", "Send feedback");
    }

    /**
     * Opens a page as whoever the test is signed in as and returns its HTML, checking it loaded.
     *
     * @param url the page to open
     * @return the page's HTML
     */
    private String page(String url) throws Exception {
        return mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /**
     * Saves a student whose name comes from their email, so first.last@wsu.edu is "First Last".
     *
     * @param studentNumber the student's WSU ID
     * @param email         the student's email, in first.last@wsu.edu form
     * @return the saved student
     */
    private Student saveStudent(String studentNumber, String email) {
        String first = email.substring(0, email.indexOf('.'));
        String last = email.substring(email.indexOf('.') + 1, email.indexOf('@'));
        return studentRepository.save(new Student(studentNumber, capitalize(first), capitalize(last), email,
                "Computer Science", null, null, "not-a-real-hash"));
    }

    /**
     * Turns "butch" into "Butch".
     *
     * @param word a lowercase word
     * @return the word with its first letter capitalized
     */
    private static String capitalize(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    /**
     * Saves a pending club the way ClubController does: the founder is its President.
     *
     * @param name    the club's name
     * @param founder the student who registered it
     * @return the saved club
     */
    private Club saveClub(String name, Student founder) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club for testing the admin pages", null, null,
                "club.contact@wsu.edu", founder);
        club.addMember(founder, ClubRole.PRESIDENT);
        return clubRepository.save(club);
    }
}
