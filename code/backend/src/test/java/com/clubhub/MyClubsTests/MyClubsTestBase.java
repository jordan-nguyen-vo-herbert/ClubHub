package com.clubhub.MyClubsTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.dto.MyClubResponse;
import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Notification;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * The test data in specs/features/my-clubs/validation.md, and the requests the FR-011 tests make. Each class in this
 * package covers one scenario in specs/features/my-clubs/requirements.md (TC-011-01 to TC-011-11). Every test runs in
 * a transaction that is rolled back afterwards, so each one starts from this same data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public abstract class MyClubsTestBase {
    // The time zone MyClubsController counts "today" in (FR-011-04)
    protected static final ZoneId PULLMAN = ZoneId.of("America/Los_Angeles");
    // No student has this WSU ID
    protected static final String UNUSED_WSU_ID = "099999999";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected StudentRepository studentRepository;

    @Autowired
    protected ClubRepository clubRepository;

    @Autowired
    protected MemberRepository memberRepository;

    @Autowired
    protected EventRepository eventRepository;

    @Autowired
    protected NotificationRepository notificationRepository;

    protected Student butch; // President of Chess Club
    protected Student priya; // Treasurer of Chess Club, Regular Member of Hiking Club, President of pending Robotics Club
    protected Student alex; // in no club
    protected Student sam; // President of Hiking Club
    protected Club chessClub;
    protected Club hikingClub;
    protected Club roboticsClub;

    @BeforeEach
    public void createTestData() {
        butch = saveStudent(SampleStudents.ALL.get(0));
        priya = saveStudent(SampleStudents.ALL.get(1));
        alex = saveStudent(SampleStudents.ALL.get(2));
        sam = saveStudent(SampleStudents.ALL.get(3));

        // Hiking Club is saved first, so Priya's memberships come out of the database in the opposite order to the
        // tiles, and only the sort by name (FR-011-01) puts Chess Club first
        hikingClub = approvedClub("Hiking Club", AreaOfInterest.SPORTS_RECREATION, "Weekend hikes around the Palouse.",
                sam);
        hikingClub.addMember(priya, ClubRole.REGULARMEMBER);
        hikingClub = clubRepository.save(hikingClub);

        chessClub = approvedClub("Chess Club", AreaOfInterest.GAMING, "Casual games every week, all skill levels welcome.",
                butch);
        chessClub.addMember(priya, ClubRole.TREASURER);
        chessClub = clubRepository.save(chessClub);

        // Registered by Priya and not reviewed yet, so Priya is its President but the club isn't running
        roboticsClub = new Club("Robotics Club", AreaOfInterest.ENGINEERING_ARCHITECTURE, "Building robots for competitions.",
                null, null, "robotics.club@wsu.edu", priya);
        roboticsClub.addMember(priya, ClubRole.PRESIDENT);
        roboticsClub = clubRepository.save(roboticsClub);
    }

    // Saves a student straight to the database, the way a created profile is stored
    protected Student saveStudent(StudentData student) {
        return studentRepository.save(new Student(student.studentNumber(), student.firstName(), student.lastName(),
                student.email(), student.major(), null, null, student.password()));
    }

    // A club the administrator approved, with its founder as President, not saved yet
    private static Club approvedClub(String name, AreaOfInterest area, String description, Student president) {
        Club club = new Club(name, area, description, null, null, "club.contact@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        club.approve();
        return club;
    }

    // Adds a student to a club with this role, the way an officer's "Add Member" saves them
    protected void addMember(Club club, Student student, ClubRole role) {
        club.addMember(student, role);
        clubRepository.save(club);
    }

    // Saves one of the club's events, created by Butch, in CUE 203
    protected Event saveEvent(Club club, String title, LocalDate date, LocalTime time) {
        Event event = new Event();
        event.setTitle(title);
        event.setEventDate(date);
        event.setEventTime(time);
        event.setLocation("CUE 203");
        event.setClub(club);
        event.setCreatedBy(butch);
        return eventRepository.save(event);
    }

    protected RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    // Opens My Clubs as this student and returns its tiles, checking the page loaded
    @SuppressWarnings("unchecked")
    protected List<MyClubResponse> tilesFor(Student student) throws Exception {
        return (List<MyClubResponse>) mockMvc.perform(get("/my-clubs").with(as(student)))
                .andExpect(status().isOk())
                .andExpect(view().name("myClubsDashboard"))
                .andReturn().getModelAndView().getModel().get("clubs");
    }

    // Opens My Clubs as this student and returns the rendered page
    protected String pageFor(Student student) throws Exception {
        return mockMvc.perform(get("/my-clubs").with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // The student clicks "Leave club" on this club's tile and confirms
    protected ResultActions leave(Club club, Student student) throws Exception {
        return mockMvc.perform(post("/clubs/" + club.getClubID() + "/leave").with(csrf()).with(as(student)));
    }

    // The student types this WSU ID on this club's tile, clicks "Make President" and confirms
    protected ResultActions transfer(Club club, Student student, String studentNumber) throws Exception {
        return mockMvc.perform(post("/clubs/" + club.getClubID() + "/transfer").with(csrf()).with(as(student))
                .param("studentNumber", studentNumber));
    }

    // Follows the redirect the way the browser does, bringing the flash messages to the next page, and returns it
    protected String followRedirect(MvcResult result, Student student) throws Exception {
        return mockMvc.perform(get(result.getResponse().getRedirectedUrl()).with(as(student))
                        .flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // The student's role in the club, or null if they aren't a member. The query reads the database, not the
    // club's member list, so a deleted membership really is gone
    protected ClubRole roleOf(Student student, Club club) {
        return memberRepository.findByStudentAndClub(student, club).map(Member::getRole).orElse(null);
    }

    // The message of every notification this student has, newest first
    protected List<String> notificationsOf(Student student) {
        List<String> messages = new ArrayList<>();
        for (Notification notification : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(student.getId())) {
            messages.add(notification.getMessage());
        }
        return messages;
    }

    // The HTML of one club's tile on a rendered My Clubs page
    protected static String tile(String page, String clubName) {
        Matcher tiles = Pattern.compile("<article.*?</article>", Pattern.DOTALL).matcher(page);
        while (tiles.find()) {
            if (tiles.group().contains(">" + clubName + "</a>")) {
                return tiles.group();
            }
        }
        throw new AssertionError("The page has no tile for " + clubName);
    }

    // The page's main content, everything after the shared header
    protected static String section(String page) {
        return page.substring(page.indexOf("<section"));
    }
}
