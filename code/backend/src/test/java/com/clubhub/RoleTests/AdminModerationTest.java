package com.clubhub.RoleTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.dto.FeedbackResponse;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Attendance;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Feedback;
import com.clubhub.entities.FeedbackCategory;
import com.clubhub.entities.Member;
import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.PictureOwner;
import com.clubhub.entities.Student;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.FeedbackRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.repository.PictureRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.service.PictureService;
import com.clubhub.support.WithMockAdmin;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * White-box tests for moderating clubs and the roles of students and the administrator, FR-009.1 (#62):
 * FR-009-10 to FR-009-15 and NFR-009-02 in specs/features/roles-and-approval/requirements.md.
 * Every test runs as the administrator (@WithMockAdmin) unless a request names a student with as(...).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
@WithMockAdmin
public class AdminModerationTest {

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
    private EventRepository eventRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private PictureService pictureService;

    @Autowired
    private PictureRepository pictureRepository;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);
    private final StudentData alex = SampleStudents.ALL.get(2);

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    // An approved club with its founder as President and these students as Regular Members
    private Club approvedClub(String name, Student president, Student... regularMembers) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club for testing moderation", null, null,
                "club.contact@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        for (Student member : regularMembers) {
            club.addMember(member, ClubRole.REGULARMEMBER);
        }
        club.approve();
        return clubRepository.save(club);
    }

    private Member membershipOf(Student student, Club club) {
        return memberRepository.findByStudentAndClub(student, club).orElseThrow();
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    /**
     * Scenario: Administrator deletes a club. Its members, join request, event, attendance and picture go with it,
     * and its students keep their profiles and profile pictures (FR-009-10).
     */
    @Test
    public void deletingAClubDeletesEverythingThatBelongsToIt() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Student requester = saveStudent(alex);
        Club club = approvedClub("Club To Delete", president, member);
        membershipRequestRepository.save(new MembershipRequest(requester, club));
        Event event = new Event();
        event.setTitle("Last Meeting");
        event.setEventDate(LocalDate.now().plusDays(7));
        event.setEventTime(LocalTime.of(18, 0));
        event.setLocation("CUE 203");
        event.setClub(club);
        event.setCreatedBy(president);
        event = eventRepository.save(event);
        attendanceRepository.save(new Attendance(event, member, true));
        assertThat(pictureService.save(PictureOwner.CLUB, club.getClubID(), png())).isNull();
        assertThat(pictureService.save(PictureOwner.STUDENT, president.getId(), png())).isNull();
        long studentsBefore = studentRepository.count();

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/delete").with(csrf()))
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("success", "Deleted Club To Delete."));

        assertThat(clubRepository.findById(club.getClubID())).isEmpty();
        assertThat(memberRepository.findByStudentAndClub(member, club)).isEmpty();
        assertThat(eventRepository.findById(event.getEventID())).isEmpty();
        assertThat(attendanceRepository.findByEvent(event)).isEmpty();
        assertThat(membershipRequestRepository.count()).isZero();
        assertThat(studentRepository.count()).isEqualTo(studentsBefore);
        assertThat(pictureRepository.findByOwnerAndOwnerId(PictureOwner.CLUB, club.getClubID())).isEmpty();
        assertThat(pictureRepository.findByOwnerAndOwnerId(PictureOwner.STUDENT, president.getId())).isPresent();
    }

    /** A small file that passes PictureService's PNG check. */
    private MockMultipartFile png() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
        return new MockMultipartFile("file", "logo.png", "image/png", png);
    }

    /**
     * Scenario: A club always has one President. Making Priya President makes Butch Vice President,
     * and the President's role can't be changed away (FR-009-11).
     */
    @Test
    public void clubAlwaysHasExactlyOnePresident() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Club club = approvedClub("One President Club", president, member);
        String rolePath = "/admin/clubs/" + club.getClubID() + "/members/";

        mockMvc.perform(post(rolePath + membershipOf(member, club).getMemberID() + "/role").with(csrf()).param("role", "PRESIDENT"))
                .andExpect(redirectedUrl("/clubs/" + club.getClubID() + "/members"))
                .andExpect(flash().attribute("success", priya.firstName() + " " + priya.lastName() + " is now President."));
        assertThat(membershipOf(member, club).getRole()).isEqualTo(ClubRole.PRESIDENT);
        assertThat(membershipOf(president, club).getRole()).isEqualTo(ClubRole.VICEPRESIDENT);

        mockMvc.perform(post(rolePath + membershipOf(member, club).getMemberID() + "/role").with(csrf()).param("role", "REGULARMEMBER"))
                .andExpect(flash().attribute("error", "A club needs a President. Make another member President first."));
        assertThat(membershipOf(member, club).getRole()).isEqualTo(ClubRole.PRESIDENT);

        mockMvc.perform(post(rolePath + membershipOf(president, club).getMemberID() + "/role").with(csrf()).param("role", "OWNER"))
                .andExpect(flash().attribute("error", "Choose a role from the list."));
        assertThat(membershipOf(president, club).getRole()).isEqualTo(ClubRole.VICEPRESIDENT);
    }

    /**
     * A membership from another club can't be changed through this club's URL.
     */
    @Test
    public void roleChangeOnlyWorksForThisClubsMembers() throws Exception {
        Student president = saveStudent(butch);
        Student otherPresident = saveStudent(priya);
        Club club = approvedClub("First Role Club", president);
        Club otherClub = approvedClub("Second Role Club", otherPresident);

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/members/"
                        + membershipOf(otherPresident, otherClub).getMemberID() + "/role").with(csrf()).param("role", "TREASURER"))
                .andExpect(status().isNotFound());
        assertThat(membershipOf(otherPresident, otherClub).getRole()).isEqualTo(ClubRole.PRESIDENT);
    }

    /**
     * Scenario: Student uses assigned officer permissions. As a Regular Member Priya is refused; once the administrator
     * makes her Treasurer she can manage members and create events (FR-009-12).
     */
    @Test
    public void assignedOfficerCanManageMembersAndCreateEvents() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        saveStudent(alex);
        Club club = approvedClub("Officer Permissions Club", president, member);
        String members = "/clubs/" + club.getClubID() + "/members";
        String events = "/clubs/" + club.getClubID() + "/events";

        mockMvc.perform(get(members).with(as(member))).andExpect(status().isForbidden());
        mockMvc.perform(post(events).with(csrf()).with(as(member)).param("title", "Game Night")
                        .param("eventDate", "2026-12-15").param("eventTime", "18:00").param("location", "CUE 203"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/members/" + membershipOf(member, club).getMemberID() + "/role")
                        .with(csrf()).param("role", "TREASURER"))
                .andExpect(flash().attribute("success", priya.firstName() + " " + priya.lastName() + " is now Treasurer."));

        mockMvc.perform(get(members).with(as(member))).andExpect(status().isOk());
        mockMvc.perform(post(members).with(csrf()).with(as(member)).param("studentNumber", alex.studentNumber()))
                .andExpect(flash().attribute("success", "Member successfully added!"));
        mockMvc.perform(post(events).with(csrf()).with(as(member)).param("title", "Game Night")
                        .param("eventDate", "2026-12-15").param("eventTime", "18:00").param("location", "CUE 203"))
                .andExpect(status().isCreated());
    }

    /**
     * Scenario: Administrator manages any club's members, and can view attendance, without being a member (FR-009-13).
     */
    @Test
    public void administratorManagesAnyClubsMembers() throws Exception {
        Student president = saveStudent(butch);
        Student newMember = saveStudent(priya);
        Student requester = saveStudent(alex);
        Club club = approvedClub("Admin Managed Club", president);
        MembershipRequest request = membershipRequestRepository.save(new MembershipRequest(requester, club));
        String members = "/clubs/" + club.getClubID() + "/members";

        mockMvc.perform(get(members))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isAdmin", true))
                .andExpect(model().attribute("roleOptions", ClubRole.values()));
        mockMvc.perform(post(members).with(csrf()).param("studentNumber", priya.studentNumber()))
                .andExpect(flash().attribute("success", "Member successfully added!"));
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/requests/" + request.getId() + "/accept").with(csrf()))
                .andExpect(flash().attribute("success", "Membership request accepted!"));

        assertThat(membershipOf(newMember, club).getRole()).isEqualTo(ClubRole.REGULARMEMBER);
        assertThat(membershipOf(requester, club).getRole()).isEqualTo(ClubRole.REGULARMEMBER);

        Event event = new Event();
        event.setTitle("Admin Visible Event");
        event.setEventDate(LocalDate.now().plusDays(3));
        event.setEventTime(LocalTime.of(17, 30));
        event.setLocation("Sloan 175");
        event.setClub(club);
        event.setCreatedBy(president);
        event = eventRepository.save(event);
        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/attendance"))
                .andExpect(status().isOk());
    }

    /**
     * The club page works for the administrator: "Manage members" shows and "Request to Join" doesn't,
     * for approved and pending clubs alike (FR-009-07, FR-009-15).
     */
    @Test
    public void clubPageWorksForTheAdministrator() throws Exception {
        Club club = approvedClub("Admin Viewed Club", saveStudent(butch));

        mockMvc.perform(get("/clubs/" + club.getClubID()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isAdmin", true))
                .andExpect(model().attribute("isOfficer", true))
                .andExpect(model().attribute("isMember", true))
                .andExpect(model().attribute("hasPendingRequest", false));
    }

    /**
     * Scenario: Administrator can't use student-only actions. Each is refused with 403 instead of failing (FR-009-15).
     */
    @Test
    public void administratorIsRefusedStudentOnlyActions() throws Exception {
        Club club = approvedClub("Student Only Club", saveStudent(butch));
        long clubsBefore = clubRepository.count();
        long feedbackBefore = feedbackRepository.count();

        mockMvc.perform(get("/clubForm")).andExpect(status().isForbidden());
        mockMvc.perform(post("/clubForm").with(csrf()).param("clubName", "Admin Club")).andExpect(status().isForbidden());
        mockMvc.perform(get("/clubs/mine")).andExpect(status().isForbidden());
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/request").with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(get("/profile")).andExpect(status().isForbidden());
        mockMvc.perform(get("/feedback")).andExpect(status().isForbidden());
        mockMvc.perform(post("/feedback").with(csrf()).param("category", "OTHER").param("message", "Hi"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events").with(csrf()).param("title", "Admin Event")
                        .param("eventDate", "2026-12-15").param("eventTime", "18:00").param("location", "CUE 203"))
                .andExpect(status().isForbidden());

        assertThat(clubRepository.count()).isEqualTo(clubsBefore);
        assertThat(feedbackRepository.count()).isEqualTo(feedbackBefore);
        assertThat(membershipRequestRepository.count()).isZero();
    }

    /**
     * FR-009-14: the administrator reads all feedback, newest first, with each sender's name and email.
     */
    @Test
    public void administratorReadsFeedbackNewestFirst() throws Exception {
        Student sender = saveStudent(butch);
        feedbackRepository.save(new Feedback(FeedbackCategory.BUG_REPORT, "First message", sender));
        Thread.sleep(5); // a later time for the second message
        feedbackRepository.save(new Feedback(FeedbackCategory.SUGGESTION, "Second message", sender));

        @SuppressWarnings("unchecked")
        List<FeedbackResponse> feedback = (List<FeedbackResponse>) mockMvc.perform(get("/admin/feedback"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/feedback"))
                .andReturn().getModelAndView().getModel().get("feedback");

        assertThat(feedback).extracting(FeedbackResponse::message).containsSubsequence("Second message", "First message");
        assertThat(feedback.get(0).senderName()).isEqualTo(butch.firstName() + " " + butch.lastName());
        assertThat(feedback.get(0).senderEmail()).isEqualTo(butch.email());
    }
}
