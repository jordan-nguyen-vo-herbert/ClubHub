package com.clubhub.NotificationTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;
import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.Notification;
import com.clubhub.entities.NotificationType;
import com.clubhub.entities.Student;
import com.clubhub.repository.AdministratorRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.MembershipRequestRepository;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.AdminPrincipal;
import com.clubhub.security.StudentPrincipal;

import java.util.List;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * White-box tests for who gets an in-app notification, FR-005.2 (#67): FR-005-01 to FR-005-05 in
 * specs/features/notifications/requirements.md. Each action is done through its real URL, the way the browser does it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class NotificationTriggersTest {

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
    private NotificationRepository notificationRepository;

    @Autowired
    private AdministratorRepository administratorRepository;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);
    private final StudentData alex = SampleStudents.ALL.get(2);
    private final StudentData fourth = SampleStudents.ALL.get(3);

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    // A club with the given President, other members with their roles, approved or pending
    private Club club(String name, boolean approved, Student president, Object... membersAndRoles) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club for testing notifications", null, null,
                "club.contact@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        for (int i = 0; i < membersAndRoles.length; i += 2) {
            club.addMember((Student) membersAndRoles[i], (ClubRole) membersAndRoles[i + 1]);
        }
        if (approved) {
            club.approve();
        }
        return clubRepository.save(club);
    }

    private List<Notification> notificationsOf(Student student) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(student.getId());
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    private RequestPostProcessor admin() {
        return user(new AdminPrincipal(administratorRepository.findByUsername("admin").orElseThrow()));
    }

    /**
     * Scenario: Members are notified by email (#67), delivered in-app. Every member gets the event's details,
     * the officer who created it too; a non-member gets nothing (FR-005-01).
     */
    @Test
    public void everyMemberIsNotifiedWhenAnEventIsCreated() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Student secondMember = saveStudent(alex);
        Student outsider = saveStudent(fourth);
        Club club = club("Event Notice Club", true, president, member, ClubRole.REGULARMEMBER, secondMember, ClubRole.REGULARMEMBER);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events").with(csrf()).with(as(president))
                        .param("title", "Game Night").param("eventDate", "2026-12-15").param("eventTime", "18:00")
                        .param("location", "CUE 203"))
                .andExpect(status().isCreated());

        for (Student student : List.of(president, member, secondMember)) {
            List<Notification> received = notificationsOf(student);
            assertThat(received).hasSize(1);
            assertThat(received.get(0).getType()).isEqualTo(NotificationType.EVENT_CREATED);
            assertThat(received.get(0).getMessage())
                    .isEqualTo("New event in Event Notice Club: Game Night on Dec 15, 2026 at 6:00 PM, CUE 203.");
            assertThat(received.get(0).getLink()).isEqualTo("/clubs/" + club.getClubID());
            assertThat(received.get(0).isRead()).isFalse();
        }
        assertThat(notificationsOf(outsider)).isEmpty();
    }

    /**
     * A refused event (a Regular Member trying) notifies nobody, because notifications only follow a success.
     */
    @Test
    public void refusedEventNotifiesNobody() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Club club = club("No Event Club", true, president, member, ClubRole.REGULARMEMBER);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events").with(csrf()).with(as(member))
                        .param("title", "Not Allowed").param("eventDate", "2026-12-15").param("eventTime", "18:00")
                        .param("location", "CUE 203"))
                .andExpect(status().isForbidden());

        assertThat(notificationsOf(president)).isEmpty();
        assertThat(notificationsOf(member)).isEmpty();
    }

    /**
     * Scenario: Founder is notified when their club is approved or rejected, with the reason (FR-005-02).
     */
    @Test
    public void founderIsNotifiedOfApprovalAndRejection() throws Exception {
        Student founder = saveStudent(butch);
        Club approved = club("Will Be Approved Club", false, founder);
        Club rejected = club("Will Be Rejected Club", false, founder);

        mockMvc.perform(post("/admin/clubs/" + approved.getClubID() + "/approve").with(csrf()).with(admin()));
        mockMvc.perform(post("/admin/clubs/" + rejected.getClubID() + "/reject").with(csrf()).with(admin())
                .param("reason", "Please add a faculty advisor."));

        List<Notification> received = notificationsOf(founder);
        assertThat(received).extracting(Notification::getType)
                .containsExactlyInAnyOrder(NotificationType.CLUB_APPROVED, NotificationType.CLUB_REJECTED);
        Notification approval = received.stream().filter(n -> n.getType() == NotificationType.CLUB_APPROVED).findFirst().orElseThrow();
        assertThat(approval.getMessage()).isEqualTo("Your club Will Be Approved Club was approved. Every student can now find it.");
        assertThat(approval.getLink()).isEqualTo("/clubs/" + approved.getClubID());
        Notification rejection = received.stream().filter(n -> n.getType() == NotificationType.CLUB_REJECTED).findFirst().orElseThrow();
        assertThat(rejection.getMessage()).isEqualTo("Your club Will Be Rejected Club was rejected: Please add a faculty advisor.");
        assertThat(rejection.getLink()).isEqualTo("/clubs/mine");
    }

    /**
     * Scenario: Members are notified when their club is deleted, and the delete still works (FR-005-03, NFR-005-03).
     */
    @Test
    public void membersAreNotifiedWhenTheirClubIsDeleted() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Club club = club("Soon Deleted Club", true, president, member, ClubRole.REGULARMEMBER);
        // An earlier notification that links to the club must not stop the delete
        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/members/"
                + memberRepository.findByStudentAndClub(member, club).orElseThrow().getMemberID() + "/role")
                .with(csrf()).with(admin()).param("role", "TREASURER"));

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/delete").with(csrf()).with(admin()))
                .andExpect(status().is3xxRedirection());

        assertThat(clubRepository.findById(club.getClubID())).isEmpty();
        for (Student student : List.of(president, member)) {
            Notification deleted = notificationsOf(student).stream()
                    .filter(n -> n.getType() == NotificationType.CLUB_DELETED).findFirst().orElseThrow();
            assertThat(deleted.getMessage()).isEqualTo("Soon Deleted Club was deleted by an administrator.");
            assertThat(deleted.getLink()).isNull();
        }
    }

    /**
     * Scenario: Join requests notify officers and the student who asked (FR-005-04).
     */
    @Test
    public void joinRequestsNotifyOfficersAndTheStudentWhoAsked() throws Exception {
        Student president = saveStudent(butch);
        Student treasurer = saveStudent(priya);
        Student regular = saveStudent(alex);
        Student requester = saveStudent(fourth);
        Club club = club("Join Notice Club", true, president, treasurer, ClubRole.TREASURER, regular, ClubRole.REGULARMEMBER);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/request").with(csrf()).with(as(requester)));

        String expected = fourth.firstName() + " " + fourth.lastName() + " asked to join Join Notice Club.";
        for (Student officer : List.of(president, treasurer)) {
            assertThat(notificationsOf(officer)).extracting(Notification::getMessage).containsExactly(expected);
            assertThat(notificationsOf(officer).get(0).getLink()).isEqualTo("/clubs/" + club.getClubID() + "/members");
        }
        assertThat(notificationsOf(regular)).isEmpty();

        MembershipRequest request = membershipRequestRepository.findByClubAndStatus(club,
                com.clubhub.entities.RequestStatus.PENDING).get(0);
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/requests/" + request.getId() + "/accept").with(csrf()).with(as(president)));
        assertThat(notificationsOf(requester)).extracting(Notification::getMessage)
                .containsExactly("Your request to join Join Notice Club was accepted.");

        Club otherClub = club("Declining Club", true, president);
        mockMvc.perform(post("/clubs/" + otherClub.getClubID() + "/request").with(csrf()).with(as(requester)));
        MembershipRequest second = membershipRequestRepository.findByClubAndStatus(otherClub,
                com.clubhub.entities.RequestStatus.PENDING).get(0);
        mockMvc.perform(post("/clubs/" + otherClub.getClubID() + "/requests/" + second.getId() + "/reject").with(csrf()).with(as(president)));
        assertThat(notificationsOf(requester)).extracting(Notification::getType).contains(NotificationType.JOIN_REJECTED);
    }

    /**
     * Scenario: Membership changes notify the student: added and removed (FR-005-05).
     */
    @Test
    public void addedAndRemovedStudentsAreNotified() throws Exception {
        Student president = saveStudent(butch);
        Student student = saveStudent(priya);
        Club club = club("Membership Notice Club", true, president);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/members").with(csrf()).with(as(president))
                .param("studentNumber", priya.studentNumber()));
        Member membership = memberRepository.findByStudentAndClub(student, club).orElseThrow();
        mockMvc.perform(post("/clubs/" + club.getClubID() + "/manage/remove/" + membership.getMemberID()).with(csrf()).with(as(president)));

        assertThat(notificationsOf(student)).extracting(Notification::getMessage).containsExactlyInAnyOrder(
                "You were added to Membership Notice Club.", "You were removed from Membership Notice Club.");
    }

    /**
     * Scenario: Membership changes notify the student: a new President, and the previous President who becomes
     * Vice President. Choosing the role someone already has sends nothing (FR-005-05).
     */
    @Test
    public void roleChangesNotifyTheMemberAndThePreviousPresident() throws Exception {
        Student president = saveStudent(butch);
        Student member = saveStudent(priya);
        Club club = club("Role Notice Club", true, president, member, ClubRole.REGULARMEMBER);
        Long memberID = memberRepository.findByStudentAndClub(member, club).orElseThrow().getMemberID();

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/members/" + memberID + "/role").with(csrf()).with(admin())
                .param("role", "PRESIDENT"));

        assertThat(notificationsOf(member)).extracting(Notification::getMessage).containsExactly("You are now President of Role Notice Club.");
        assertThat(notificationsOf(president)).extracting(Notification::getMessage).containsExactly("You are now Vice President of Role Notice Club.");

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/members/" + memberID + "/role").with(csrf()).with(admin())
                .param("role", "PRESIDENT"));
        assertThat(notificationsOf(member)).hasSize(1);
    }
}
