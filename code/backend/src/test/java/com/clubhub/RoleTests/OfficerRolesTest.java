package com.clubhub.RoleTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
 * Every role except Regular Member is an officer who can manage the club (FR-009-12, ClubRole.isOfficer).
 * AdminModerationTest shows a President and a Treasurer doing it; these cover the other two officer roles,
 * Vice President and Secretary, through the same URLs the browser uses.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class OfficerRolesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private EventRepository eventRepository;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);
    private final StudentData alex = SampleStudents.ALL.get(2);

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    /**
     * Priya holds the role in an approved club whose President is Butch. She opens the member management page,
     * adds Alex, and creates an event, the same three actions AdminModerationTest checks for a Treasurer.
     */
    @ParameterizedTest(name = "a {0} can manage the club")
    @EnumSource(value = ClubRole.class, names = {"VICEPRESIDENT", "SECRETARY"})
    public void officerCanManageMembersAndCreateEvents(ClubRole role) throws Exception {
        Student president = saveStudent(butch);
        Student officer = saveStudent(priya);
        Student newMember = saveStudent(alex);
        Club club = new Club(role.getRole() + " Club", AreaOfInterest.GAMING, "A club for testing officer roles",
                null, null, "club.contact@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        club.addMember(officer, role);
        club.approve();
        club = clubRepository.save(club);
        String members = "/clubs/" + club.getClubID() + "/members";

        mockMvc.perform(get(members).with(as(officer)))
                .andExpect(status().isOk());

        mockMvc.perform(post(members).with(csrf()).with(as(officer)).param("studentNumber", alex.studentNumber()))
                .andExpect(flash().attribute("success", "Member successfully added!"));
        assertThat(memberRepository.findByStudentAndClub(newMember, club)).isPresent();

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events").with(csrf()).with(as(officer))
                        .param("title", "Game Night").param("eventDate", "2026-12-15").param("eventTime", "18:00")
                        .param("location", "CUE 203"))
                .andExpect(status().isCreated());
        assertThat(eventRepository.findByClub(club)).hasSize(1);
    }
}
