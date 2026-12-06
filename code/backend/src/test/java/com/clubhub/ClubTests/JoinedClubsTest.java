package com.clubhub.ClubTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MembershipRequestRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * My clubs (/clubs/joined): the clubs a student belongs to, with Manage only where they're an officer,
 * and the join requests still waiting for an officer. Only students can open it, like My Club Requests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class JoinedClubsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private MembershipRequestRepository membershipRequestRepository;

    @Test
    public void listsEachClubWithTheStudentsRoleAndManageOnlyForOfficers() throws Exception {
        Student daniel = saveStudent("011955580", "Daniel", "daniel.diyali@wsu.edu");
        Student other = saveStudent("011111111", "Priya", "priya.patel@wsu.edu");
        Club chess = saveClub("Chess Club", daniel, true);
        Club hiking = saveClub("Hiking Club", other, true);
        hiking.addMember(daniel, ClubRole.REGULARMEMBER);
        clubRepository.save(hiking);

        String page = page(daniel);

        assertThat(page).contains("<title>My Clubs - ClubHub</title>", "Chess Club", "Hiking Club", "President",
                "Regular Member");
        assertThat(page).contains("href=\"/clubs/" + chess.getClubID() + "/members\"");
        assertThat(page).doesNotContain("href=\"/clubs/" + hiking.getClubID() + "/members\"");
        assertThat(page).contains("href=\"/clubs/" + hiking.getClubID() + "\"", "View club");
    }

    @Test
    public void showsPendingJoinRequestsSeparately() throws Exception {
        Student daniel = saveStudent("011955580", "Daniel", "daniel.diyali@wsu.edu");
        Student founder = saveStudent("011111111", "Priya", "priya.patel@wsu.edu");
        Club boardGames = saveClub("Board Game Society", founder, true);
        membershipRequestRepository.save(new MembershipRequest(daniel, boardGames));

        String page = page(daniel);

        assertThat(page).contains("Waiting for an officer", "Board Game Society", "Request sent");
        assertThat(page).contains("You haven't joined any clubs yet.");
    }

    @Test
    public void leavesOutClubsTheStudentIsNotIn() throws Exception {
        Student daniel = saveStudent("011955580", "Daniel", "daniel.diyali@wsu.edu");
        Student other = saveStudent("011111111", "Priya", "priya.patel@wsu.edu");
        saveClub("Someone Elses Club", other, true);

        String page = page(daniel);

        assertThat(page).doesNotContain("Someone Elses Club", "Waiting for an officer");
        assertThat(page).contains("You haven't joined any clubs yet.", "href=\"/clubs/search\"");
    }

    @Test
    public void foundersPendingClubShowsItsStatusAndCanStillBeManaged() throws Exception {
        Student daniel = saveStudent("011955580", "Daniel", "daniel.diyali@wsu.edu");
        Club pending = saveClub("Pending Robotics", daniel, false);

        String page = page(daniel);

        assertThat(page).contains("Pending Robotics", ">Pending<", "href=\"/clubs/" + pending.getClubID() + "/members\"");
    }

    @Test
    public void studentHeaderLinksToMyClubs() throws Exception {
        Student daniel = saveStudent("011955580", "Daniel", "daniel.diyali@wsu.edu");

        String page = page(daniel);
        String header = page.substring(page.indexOf("<header"), page.indexOf("</header>"));

        assertThat(header).contains("href=\"/clubs/joined\">My clubs</a>");
    }

    @Test
    @WithMockAdmin
    public void administratorIsRefused() throws Exception {
        mockMvc.perform(get("/clubs/joined")).andExpect(status().isForbidden());
    }

    @Test
    public void signedOutVisitorGoesToSignIn() throws Exception {
        mockMvc.perform(get("/clubs/joined"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    /**
     * Opens My clubs as a student and checks it loaded.
     *
     * @param student the signed-in student
     * @return the page's HTML
     */
    private String page(Student student) throws Exception {
        return mockMvc.perform(get("/clubs/joined").with(user(new StudentPrincipal(student))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private Student saveStudent(String studentNumber, String firstName, String email) {
        return studentRepository.save(new Student(studentNumber, firstName, "Tester", email, "Computer Science",
                null, null, "not-a-real-hash"));
    }

    /**
     * Saves a club the way ClubController does, with the founder as President.
     *
     * @param name     the club's name
     * @param founder  the student who registered it
     * @param approved whether an administrator has approved it yet
     * @return the saved club
     */
    private Club saveClub(String name, Student founder, boolean approved) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club for testing My clubs", null, null,
                "club@wsu.edu", founder);
        club.addMember(founder, ClubRole.PRESIDENT);
        if (approved) {
            club.approve();
        }
        return clubRepository.save(club);
    }
}
