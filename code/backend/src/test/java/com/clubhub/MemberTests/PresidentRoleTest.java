package com.clubhub.MemberTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The club's President changing other members' roles from Manage members. Only the President can, and not to or from
 * President, since handing over the presidency goes through My Clubs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class PresidentRoleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    public void presidentMakesAMemberTreasurerAndTheyAreNotified() throws Exception {
        Student president = saveStudent("920000001", "Pat", "role.president@wsu.edu");
        Student member = saveStudent("920000002", "Mia", "role.member@wsu.edu");
        Club club = saveClub(president, member);

        mockMvc.perform(post(rolePath(club, member)).param("role", "TREASURER").with(as(president)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("success", "Mia Tester is now Treasurer."));

        assertThat(membership(member, club).getRole()).isEqualTo(ClubRole.TREASURER);
        assertThat(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(member.getId())).isNotEmpty();
    }

    @Test
    public void presidentSeesARolePickerForOthersButNotForThemselves() throws Exception {
        Student president = saveStudent("920000003", "Pat", "role.picker@wsu.edu");
        Student member = saveStudent("920000004", "Mia", "role.picker.member@wsu.edu");
        Club club = saveClub(president, member);

        String page = mockMvc.perform(get("/clubs/" + club.getClubID() + "/members").with(as(president)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).contains("action=\"" + rolePath(club, member) + "\"", "Save role", "Treasurer");
        assertThat(page).doesNotContain("action=\"" + rolePath(club, president) + "\"", "value=\"PRESIDENT\"");
    }

    @Test
    public void otherOfficersDoNotGetThePickerAndAreRefused() throws Exception {
        Student president = saveStudent("920000005", "Pat", "role.top@wsu.edu");
        Student vice = saveStudent("920000006", "Vic", "role.vice@wsu.edu");
        Student member = saveStudent("920000007", "Mia", "role.plain@wsu.edu");
        Club club = saveClub(president, member);
        club.addMember(vice, ClubRole.VICEPRESIDENT);
        clubRepository.save(club);

        String page = mockMvc.perform(get("/clubs/" + club.getClubID() + "/members").with(as(vice)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).doesNotContain("Save role");

        mockMvc.perform(post(rolePath(club, member)).param("role", "SECRETARY").with(as(vice)).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(membership(member, club).getRole()).isEqualTo(ClubRole.REGULARMEMBER);
    }

    @Test
    public void presidentCannotHandOverThePresidencyHere() throws Exception {
        Student president = saveStudent("920000008", "Pat", "role.handover@wsu.edu");
        Student member = saveStudent("920000009", "Mia", "role.handover.member@wsu.edu");
        Club club = saveClub(president, member);

        mockMvc.perform(post(rolePath(club, member)).param("role", "PRESIDENT").with(as(president)).with(csrf()))
                .andExpect(flash().attribute("error",
                        "Choose Vice President, Treasurer, Secretary or Regular Member. To hand over the presidency, use My Clubs."));
        mockMvc.perform(post(rolePath(club, president)).param("role", "REGULARMEMBER").with(as(president)).with(csrf()))
                .andExpect(flash().attribute("error", "The President's role can't be changed here."));

        assertThat(membership(member, club).getRole()).isEqualTo(ClubRole.REGULARMEMBER);
        assertThat(membership(president, club).getRole()).isEqualTo(ClubRole.PRESIDENT);
    }

    @Test
    public void presidentOfAnotherClubIsRefused() throws Exception {
        Student president = saveStudent("920000010", "Pat", "role.home@wsu.edu");
        Student member = saveStudent("920000011", "Mia", "role.home.member@wsu.edu");
        Student outsider = saveStudent("920000012", "Oz", "role.outsider@wsu.edu");
        Club club = saveClub(president, member);
        saveClub(outsider);

        mockMvc.perform(post(rolePath(club, member)).param("role", "SECRETARY").with(as(outsider)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    private String rolePath(Club club, Student student) {
        return "/clubs/" + club.getClubID() + "/members/" + membership(student, club).getMemberID() + "/role";
    }

    private Member membership(Student student, Club club) {
        return memberRepository.findByStudentAndClub(student, club).orElseThrow();
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    private Student saveStudent(String studentNumber, String firstName, String email) {
        return studentRepository.save(new Student(studentNumber, firstName, "Tester", email, "Computer Science",
                null, null, "not-a-real-hash"));
    }

    /**
     * Saves an approved club with the first student as President and the rest as regular members.
     *
     * @param president the club's president
     * @param members   regular members
     * @return the saved club
     */
    private Club saveClub(Student president, Student... members) {
        Club club = new Club("Roles Test Club", AreaOfInterest.GAMING, "A club for testing roles", null, null,
                "roles.test@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        for (Student member : members) {
            club.addMember(member, ClubRole.REGULARMEMBER);
        }
        club.approve();
        return clubRepository.save(club);
    }
}
