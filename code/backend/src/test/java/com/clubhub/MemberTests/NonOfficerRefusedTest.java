package com.clubhub.MemberTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.RequestStatus;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-004-05 Non-officer cannot manage members (FR-004-05, NFR-004-01). Priya is a Regular Member of Chess Club,
 * whose President is Butch, and each officer action Priya tries is refused with 403 Forbidden and changes nothing.
 * The requests go straight to the URLs, the way a student could send them without the page's buttons, because the
 * check has to be on the server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class NonOfficerRefusedTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MembershipRequestRepository membershipRequestRepository;

    @Autowired
    private EntityManager entityManager;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);
    private final StudentData alex = SampleStudents.ALL.get(2);

    private Student president;
    private Student regularMember;
    private Student outsider;
    private Club club;

    // Butch is President and Priya a Regular Member of an approved club. Alex isn't in it
    @BeforeEach
    public void createClub() {
        president = saveStudent(butch);
        regularMember = saveStudent(priya);
        outsider = saveStudent(alex);
        club = new Club("Chess Club", AreaOfInterest.GAMING, "A club for testing member management",
                null, null, "club.contact@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        club.addMember(regularMember, ClubRole.REGULARMEMBER);
        club.approve();
        club = clubRepository.save(club);
    }

    // Step 1 of TC-004-05: Priya tries to add Alex by WSU ID
    @Test
    public void regularMemberCannotAddAMember() throws Exception {
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/members").with(csrf()).with(as(regularMember))
                        .param("studentNumber", alex.studentNumber()))
                .andExpect(status().isForbidden());

        assertThat(memberRepository.findByStudentAndClub(outsider, club)).isEmpty();
    }

    // Step 2 of TC-004-05: Priya tries to remove Butch
    @Test
    public void regularMemberCannotRemoveAMember() throws Exception {
        Long butchsMembership = memberRepository.findByStudentAndClub(president, club).orElseThrow().getMemberID();
        // Save the setup and forget the loaded objects, so the controller loads fresh ones like a real request.
        // Otherwise the club's cascade (CascadeType.ALL on Club.members) saves a deleted membership again before
        // the check below runs, and the check could never see a removal
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/manage/remove/" + butchsMembership)
                        .with(csrf()).with(as(regularMember)))
                .andExpect(status().isForbidden());

        assertThat(memberRepository.findByStudentAndClub(president, club)).isPresent();
    }

    @Test
    public void regularMemberCannotAcceptAJoinRequest() throws Exception {
        MembershipRequest request = membershipRequestRepository.save(new MembershipRequest(outsider, club));

        mockMvc.perform(post(requestPath(request) + "/accept").with(csrf()).with(as(regularMember)))
                .andExpect(status().isForbidden());

        assertThat(memberRepository.findByStudentAndClub(outsider, club)).isEmpty();
        assertThat(statusOf(request)).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    public void regularMemberCannotRejectAJoinRequest() throws Exception {
        MembershipRequest request = membershipRequestRepository.save(new MembershipRequest(outsider, club));

        mockMvc.perform(post(requestPath(request) + "/reject").with(csrf()).with(as(regularMember)))
                .andExpect(status().isForbidden());

        assertThat(statusOf(request)).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    public void regularMemberCannotSeeJoinRequests() throws Exception {
        mockMvc.perform(get("/clubs/" + club.getClubID() + "/requests").with(as(regularMember)))
                .andExpect(status().isForbidden());
    }

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    private String requestPath(MembershipRequest request) {
        return "/clubs/" + club.getClubID() + "/requests/" + request.getId();
    }

    // Looks the request up again by its ID, the way the controller finds it
    private RequestStatus statusOf(MembershipRequest request) {
        return membershipRequestRepository.findById(request.getId()).orElseThrow().getStatus();
    }
}
