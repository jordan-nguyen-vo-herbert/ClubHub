package com.clubhub.NotificationTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.dto.NotificationResponse;
import com.clubhub.entities.Notification;
import com.clubhub.entities.NotificationType;
import com.clubhub.entities.Student;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.WithMockAdmin;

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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * White-box tests for reading notifications, FR-005.2 (#67): FR-005-07 to FR-005-09 and NFR-005-01, NFR-005-04 in
 * specs/features/notifications/requirements.md. The requests render the
 * real notifications.html, so a broken template fails these tests too.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class NotificationPageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private final StudentData butch = SampleStudents.ALL.get(0);
    private final StudentData priya = SampleStudents.ALL.get(1);

    // Saves a student straight to the database, the way a created profile is stored
    private Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    // A notification for this student, saved directly; a short pause keeps their times in order
    private Notification notify(Student student, String message, String link) throws InterruptedException {
        Thread.sleep(5);
        return notificationRepository.save(new Notification(student, NotificationType.EVENT_CREATED, message, link));
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    @SuppressWarnings("unchecked")
    private List<NotificationResponse> pageFor(Student student) throws Exception {
        return (List<NotificationResponse>) mockMvc.perform(get("/notifications").with(as(student)))
                .andExpect(status().isOk())
                .andExpect(view().name("notifications"))
                .andReturn().getModelAndView().getModel().get("notifications");
    }

    /**
     * Scenario: Student reads their notifications. Newest first, with the unread count (FR-005-07).
     */
    @Test
    public void studentSeesTheirNotificationsNewestFirstWithTheUnreadCount() throws Exception {
        Student student = saveStudent(priya);
        notify(student, "First", "/clubs/1");
        Notification second = notify(student, "Second", "/clubs/2");
        notify(student, "Third", null);
        second.markRead();
        notificationRepository.save(second);

        mockMvc.perform(get("/notifications").with(as(student)))
                .andExpect(model().attribute("unreadCount", 2L));
        List<NotificationResponse> page = pageFor(student);
        assertThat(page).extracting(NotificationResponse::message).containsExactly("Third", "Second", "First");
        assertThat(page).extracting(NotificationResponse::read).containsExactly(false, true, false);
        assertThat(page.get(0).label()).isEqualTo("New event");
    }

    /**
     * Scenario: Student reads their notifications. Marking one read opens its link; one without a link,
     * or with a link outside ClubHub, goes back to the list; marking all read leaves none unread (FR-005-08).
     */
    @Test
    public void markingReadOpensTheLinkAndMarkAllReadClearsTheCount() throws Exception {
        Student student = saveStudent(priya);
        Notification withLink = notify(student, "Has a link", "/clubs/7");
        Notification noLink = notify(student, "No link", null);
        Notification outside = notify(student, "Bad link", "//elsewhere.example");
        notify(student, "Still unread", null);

        mockMvc.perform(post("/notifications/" + withLink.getId() + "/read").with(csrf()).with(as(student)))
                .andExpect(redirectedUrl("/clubs/7"));
        mockMvc.perform(post("/notifications/" + noLink.getId() + "/read").with(csrf()).with(as(student)))
                .andExpect(redirectedUrl("/notifications"));
        mockMvc.perform(post("/notifications/" + outside.getId() + "/read").with(csrf()).with(as(student)))
                .andExpect(redirectedUrl("/notifications"));
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(student.getId())).isEqualTo(1);

        mockMvc.perform(post("/notifications/read-all").with(csrf()).with(as(student)))
                .andExpect(redirectedUrl("/notifications"));
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(student.getId())).isZero();
    }

    /**
     * Scenario: Students only see their own notifications. Another student's is "not found" and stays unchanged
     * (NFR-005-01).
     */
    @Test
    public void studentsOnlySeeTheirOwnNotifications() throws Exception {
        Student owner = saveStudent(priya);
        Student other = saveStudent(butch);
        Notification priyas = notify(owner, "Only for Priya", "/clubs/1");

        assertThat(pageFor(other)).isEmpty();
        mockMvc.perform(post("/notifications/" + priyas.getId() + "/read").with(csrf()).with(as(other)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/notifications/read-all").with(csrf()).with(as(other)));

        assertThat(notificationRepository.findById(priyas.getId()).orElseThrow().isRead()).isFalse();
    }

    /**
     * FR-005-09: every page knows the unread count, 0 when signed out.
     */
    @Test
    public void everyPageHasTheUnreadCount() throws Exception {
        Student student = saveStudent(priya);
        notify(student, "One", null);
        notify(student, "Two", null);

        mockMvc.perform(get("/").with(as(student)))
                .andExpect(model().attribute("unreadNotificationCount", 2L));
        mockMvc.perform(get("/"))
                .andExpect(model().attribute("unreadNotificationCount", 0L));
    }

    /**
     * Scenario: Administrator has no notifications page (NFR-005-04), and their unread count is 0.
     */
    @Test
    @WithMockAdmin
    public void administratorIsRefusedTheNotificationsPage() throws Exception {
        mockMvc.perform(get("/notifications")).andExpect(status().isForbidden());
        mockMvc.perform(post("/notifications/read-all").with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(get("/")).andExpect(model().attribute("unreadNotificationCount", 0L));
    }

    /**
     * The real notifications page shows each message, "Open" for one with a link and "Mark as read" for one
     * without, highlights unread ones, and offers "Mark all as read" while something is unread (FR-005-07, FR-005-08).
     */
    @Test
    public void pageShowsTheNotificationsAndTheirActions() throws Exception {
        Student student = saveStudent(priya);
        Notification withLink = notify(student, "New event in Chess Club: Game Night.", "/clubs/7");
        notify(student, "Chess Club was deleted by an administrator.", null);

        mockMvc.perform(get("/notifications").with(as(student)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Notifications - ClubHub</title>")))
                .andExpect(content().string(containsString("2 unread")))
                .andExpect(content().string(containsString("New event in Chess Club: Game Night.")))
                .andExpect(content().string(containsString("Chess Club was deleted by an administrator.")))
                .andExpect(content().string(containsString("/notifications/" + withLink.getId() + "/read")))
                .andExpect(content().string(containsString(">Open</button>")))
                .andExpect(content().string(containsString(">Mark as read</button>")))
                .andExpect(content().string(containsString("Mark all as read")))
                .andExpect(content().string(containsString("review-card notification unread")));

        mockMvc.perform(post("/notifications/read-all").with(csrf()).with(as(student)));
        mockMvc.perform(get("/notifications").with(as(student)))
                .andExpect(content().string(containsString("0 unread")))
                .andExpect(content().string(not(containsString("Mark all as read"))))
                .andExpect(content().string(not(containsString(">Mark as read</button>"))));
    }

    /**
     * A student with nothing yet sees the empty message.
     */
    @Test
    public void pageSaysWhenThereAreNoNotifications() throws Exception {
        mockMvc.perform(get("/notifications").with(as(saveStudent(priya))))
                .andExpect(content().string(containsString("No notifications yet.")));
    }

    /**
     * FR-005-09: the header links to the notifications page for students, with the unread count as a badge
     * that disappears at 0. Signed-out visitors and the administrator don't get the link.
     */
    @Test
    public void headerShowsTheNotificationsLinkAndUnreadBadge() throws Exception {
        Student student = saveStudent(priya);
        notify(student, "One", null);
        notify(student, "Two", null);

        mockMvc.perform(get("/").with(as(student)))
                .andExpect(content().string(containsString("href=\"/notifications\">Notifications<span class=\"nav-badge\">2</span>")));

        mockMvc.perform(post("/notifications/read-all").with(csrf()).with(as(student)));
        mockMvc.perform(get("/").with(as(student)))
                .andExpect(content().string(containsString("href=\"/notifications\">Notifications</a>")))
                .andExpect(content().string(not(containsString("nav-badge"))));

        mockMvc.perform(get("/"))
                .andExpect(content().string(not(containsString("href=\"/notifications\""))));
    }

    /**
     * The administrator's header has no notifications link, because the page refuses them (NFR-005-04).
     */
    @Test
    @WithMockAdmin
    public void administratorsHeaderHasNoNotificationsLink() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(content().string(not(containsString("href=\"/notifications\""))));
    }
}
