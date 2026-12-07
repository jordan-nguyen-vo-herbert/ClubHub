package com.clubhub.EventTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Attendance;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Student;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.WithMockAdmin;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The browser pages for club events and analytics: the events calendar with its add-event form (FR-005.3, #68),
 * taking attendance, and the analytics dashboard (FR-007.2, #70). The JSON endpoints behind them have their own
 * tests in ClubEventsControllerTest and AnalyticsControllerTest; these check what each kind of user sees.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class ClubEventPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Test
    public void memberSeesTheMonthsEventsButNoAddForm() throws Exception {
        Student president = saveStudent("910000001", "Pat", "events.president@wsu.edu");
        Student member = saveStudent("910000002", "Mia", "events.member@wsu.edu");
        Club club = saveClub(president, member);
        LocalDate date = LocalDate.now().plusDays(3);
        saveEvent(club, president, "Spring Tournament", date);

        String page = getPage("/clubs/" + club.getClubID() + "/calendar?month=" + YearMonth.from(date), member);

        assertThat(page).contains("<title>Events Test Club Events - ClubHub</title>", "Spring Tournament",
                "data-date=\"" + date + "\"", "Next up");
        assertThat(page).doesNotContain("id=\"event-form\"", "Take attendance");
    }

    @Test
    public void officerGetsTheAddEventFormAndAttendanceLinks() throws Exception {
        Student president = saveStudent("910000003", "Pat", "events.officer@wsu.edu");
        Club club = saveClub(president);
        LocalDate date = LocalDate.now().plusDays(3);
        Event event = saveEvent(club, president, "Officer Meeting", date);

        String page = getPage("/clubs/" + club.getClubID() + "/calendar?month=" + YearMonth.from(date), president);

        assertThat(page).contains("id=\"event-form\"", "action=\"/clubs/" + club.getClubID() + "/events\"",
                "name=\"_csrf\"", "Add event");
        assertThat(page).contains("href=\"/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/check-in\"");
        assertThat(page).contains("href=\"/clubs/" + club.getClubID() + "/dashboard\"");
    }

    @Test
    @WithMockAdmin
    public void administratorSeesTheCalendarButCannotAddEvents() throws Exception {
        Student president = saveStudent("910000004", "Pat", "events.admin.club@wsu.edu");
        Club club = saveClub(president);

        String page = mockMvc.perform(get("/clubs/" + club.getClubID() + "/calendar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).contains("No upcoming events.");
        assertThat(page).doesNotContain("id=\"event-form\"");
    }

    @Test
    public void madeUpMonthFallsBackToThisMonth() throws Exception {
        Student president = saveStudent("910000005", "Pat", "events.month@wsu.edu");
        Club club = saveClub(president);

        String page = getPage("/clubs/" + club.getClubID() + "/calendar?month=not-a-month", president);

        assertThat(page).contains("data-date=\"" + LocalDate.now() + "\"");
    }

    @Test
    public void clubPageLinksToItsCalendar() throws Exception {
        Student president = saveStudent("910000006", "Pat", "events.link@wsu.edu");
        Student member = saveStudent("910000007", "Mia", "events.link.member@wsu.edu");
        Club club = saveClub(president, member);

        String page = getPage("/clubs/" + club.getClubID(), member);

        assertThat(page).contains("href=\"/clubs/" + club.getClubID() + "/calendar\"");
        assertThat(page).doesNotContain("href=\"/clubs/" + club.getClubID() + "/dashboard\"");
    }

    @Test
    public void attendancePageListsEveryMemberAndTicksWhoCame() throws Exception {
        Student president = saveStudent("910000008", "Pat", "attend.president@wsu.edu");
        Student member = saveStudent("910000009", "Mia", "attend.member@wsu.edu");
        Club club = saveClub(president, member);
        Event event = saveEvent(club, president, "Game Night", LocalDate.now());
        attendanceRepository.save(new Attendance(event, member, true));
        attendanceRepository.save(new Attendance(event, president, false));

        String page = getPage("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/check-in", president);

        assertThat(page).contains("Game Night", "Pat Tester", "Mia Tester", "Save attendance",
                "Attendance was recorded before.");
        assertThat(page).containsPattern("value=\"" + member.getId() + "\"\\s+checked");
        assertThat(page).doesNotContainPattern("value=\"" + president.getId() + "\"\\s+checked");
    }

    @Test
    public void regularMemberCannotTakeAttendance() throws Exception {
        Student president = saveStudent("910000010", "Pat", "attend.owner@wsu.edu");
        Student member = saveStudent("910000011", "Mia", "attend.regular@wsu.edu");
        Club club = saveClub(president, member);
        Event event = saveEvent(club, president, "Game Night", LocalDate.now());

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/check-in")
                        .with(as(member)))
                .andExpect(status().isForbidden());
    }

    @Test
    public void eventFromAnotherClubIsNotFound() throws Exception {
        Student president = saveStudent("910000012", "Pat", "attend.mixup@wsu.edu");
        Club club = saveClub(president);
        Club otherClub = saveClub(president);
        Event otherEvent = saveEvent(otherClub, president, "Elsewhere", LocalDate.now());

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events/" + otherEvent.getEventID() + "/check-in")
                        .with(as(president)))
                .andExpect(status().isNotFound());
    }

    @Test
    public void dashboardShowsTotalsPerEventAndMostActive() throws Exception {
        Student president = saveStudent("910000013", "Pat", "dash.president@wsu.edu");
        Student member = saveStudent("910000014", "Mia", "dash.member@wsu.edu");
        Club club = saveClub(president, member);
        Event first = saveEvent(club, president, "Kickoff", LocalDate.now().minusDays(7));
        Event second = saveEvent(club, president, "Workshop", LocalDate.now().minusDays(1));
        attendanceRepository.save(new Attendance(first, president, true));
        attendanceRepository.save(new Attendance(first, member, true));
        attendanceRepository.save(new Attendance(second, president, true));
        attendanceRepository.save(new Attendance(second, member, false));

        String page = getPage("/clubs/" + club.getClubID() + "/dashboard", president);

        assertThat(page).contains("<title>Events Test Club Analytics - ClubHub</title>", "Total members",
                "Kickoff", "Workshop", "2 of 2", "1 of 2", "75%", "class=\"bar-chart\"");
        assertThat(page).contains("Pat Tester", "2 of 2 events");
        assertThat(page).doesNotContain("Not enough data to display analytics");
    }

    @Test
    public void dashboardWithoutAttendanceSaysThereIsNotEnoughData() throws Exception {
        Student president = saveStudent("910000015", "Pat", "dash.empty@wsu.edu");
        Club club = saveClub(president);
        saveEvent(club, president, "Unrecorded", LocalDate.now().plusDays(2));

        String page = getPage("/clubs/" + club.getClubID() + "/dashboard", president);

        assertThat(page).contains("Not enough data to display analytics", "Go to the events calendar");
        assertThat(page).doesNotContain("class=\"bar-chart\"");
    }

    @Test
    public void regularMemberCannotOpenTheDashboard() throws Exception {
        Student president = saveStudent("910000016", "Pat", "dash.owner@wsu.edu");
        Student member = saveStudent("910000017", "Mia", "dash.regular@wsu.edu");
        Club club = saveClub(president, member);

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/dashboard").with(as(member)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockAdmin
    public void administratorCanOpenTheDashboard() throws Exception {
        Student president = saveStudent("910000018", "Pat", "dash.admin.club@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/dashboard")).andExpect(status().isOk());
    }

    @Test
    public void signedOutVisitorGoesToSignIn() throws Exception {
        Student president = saveStudent("910000019", "Pat", "dash.anon@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/calendar")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/clubs/" + club.getClubID() + "/dashboard")).andExpect(status().is3xxRedirection());
    }

    @Test
    public void officerAddsAGuestWhoIsNotInTheClub() throws Exception {
        Student president = saveStudent("910000020", "Pat", "guest.president@wsu.edu");
        Student visitor = saveStudent("910000021", "Gina", "guest.visitor@wsu.edu");
        Club club = saveClub(president);
        Event event = saveEvent(club, president, "Open Night", LocalDate.now());
        String checkIn = "/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/check-in";

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/guests")
                        .param("studentNumber", " 910000021 ").with(as(president)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("guestAdded", "Gina Tester added as a guest."));

        assertThat(attendanceRepository.findByEventAndStudent_Id(event, visitor.getId())).isPresent();
        String page = getPage(checkIn, president);
        assertThat(page).contains("Gina Tester", "WSU ID 910000021", "Guest", "Remove");
    }

    @Test
    public void memberOrUnknownWsuIdCannotBeAddedAsAGuest() throws Exception {
        Student president = saveStudent("910000022", "Pat", "guest.owner@wsu.edu");
        Club club = saveClub(president);
        Event event = saveEvent(club, president, "Open Night", LocalDate.now());
        String guests = "/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/guests";

        mockMvc.perform(post(guests).param("studentNumber", "910000022").with(as(president)).with(csrf()))
                .andExpect(flash().attribute("guestError", "Pat is already a member. Tick them in the list above."));
        mockMvc.perform(post(guests).param("studentNumber", "000000000").with(as(president)).with(csrf()))
                .andExpect(flash().attribute("guestError",
                        "No student found with that WSU ID. Guests need a ClubHub profile."));
        mockMvc.perform(post(guests).param("studentNumber", " ").with(as(president)).with(csrf()))
                .andExpect(flash().attribute("guestError", "Please enter a WSU ID."));
    }

    @Test
    public void regularMemberCannotAddGuests() throws Exception {
        Student president = saveStudent("910000023", "Pat", "guest.boss@wsu.edu");
        Student member = saveStudent("910000024", "Mia", "guest.regular@wsu.edu");
        saveStudent("910000025", "Gina", "guest.friend@wsu.edu");
        Club club = saveClub(president, member);
        Event event = saveEvent(club, president, "Open Night", LocalDate.now());

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/guests")
                        .param("studentNumber", "910000025").with(as(member)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    public void removingAGuestDeletesTheirAttendance() throws Exception {
        Student president = saveStudent("910000026", "Pat", "guest.remover@wsu.edu");
        Student visitor = saveStudent("910000027", "Gina", "guest.removed@wsu.edu");
        Club club = saveClub(president);
        Event event = saveEvent(club, president, "Open Night", LocalDate.now());
        attendanceRepository.save(new Attendance(event, visitor, true));

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events/" + event.getEventID() + "/guests/"
                        + visitor.getId() + "/remove").with(as(president)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(attendanceRepository.findByEventAndStudent_Id(event, visitor.getId())).isEmpty();
    }

    @Test
    public void dashboardSplitsMembersAndGuests() throws Exception {
        Student president = saveStudent("910000028", "Pat", "guest.stats@wsu.edu");
        Student visitor = saveStudent("910000029", "Gina", "guest.stats.visitor@wsu.edu");
        Club club = saveClub(president);
        Event event = saveEvent(club, president, "Open Night", LocalDate.now());
        attendanceRepository.save(new Attendance(event, president, true));
        attendanceRepository.save(new Attendance(event, visitor, true));

        String page = getPage("/clubs/" + club.getClubID() + "/dashboard", president);
        assertThat(page).contains("1 members · 1 guest", "Gina Tester", "· Guest", "100%");
    }

    @Test
    public void eventSavesItsEndTimeAndTheCalendarShowsTheRange() throws Exception {
        Student president = saveStudent("910000030", "Pat", "end.president@wsu.edu");
        Club club = saveClub(president);
        LocalDate date = LocalDate.now().plusDays(3);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events")
                        .param("title", "Long Game Night").param("eventDate", date.toString())
                        .param("eventTime", "18:00").param("endTime", "20:30").param("location", "CUE 203")
                        .with(as(president)).with(csrf()))
                .andExpect(status().isCreated());

        assertThat(eventRepository.findByClub(club).get(0).getEndTime()).isEqualTo(LocalTime.of(20, 30));
        String page = getPage("/clubs/" + club.getClubID() + "/calendar?month=" + YearMonth.from(date), president);
        assertThat(page).contains("6:00 PM – 8:30 PM · CUE 203", "id=\"endTime\"");
    }

    @Test
    public void endTimeBeforeTheStartIsRefused() throws Exception {
        Student president = saveStudent("910000031", "Pat", "end.backwards@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events")
                        .param("title", "Backwards").param("eventDate", LocalDate.now().plusDays(3).toString())
                        .param("eventTime", "18:00").param("endTime", "17:00").param("location", "CUE 203")
                        .with(as(president)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.endTime").value("End time must be after the start time"));

        assertThat(eventRepository.findByClub(club)).isEmpty();
    }

    @Test
    public void eventCanRunPastMidnight() throws Exception {
        Student president = saveStudent("910000032", "Pat", "end.overnight@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events")
                        .param("title", "Stargazing").param("eventDate", LocalDate.now().plusDays(3).toString())
                        .param("eventTime", "22:00").param("endTime", "01:00").param("location", "Observatory")
                        .with(as(president)).with(csrf()))
                .andExpect(status().isCreated());

        assertThat(eventRepository.findByClub(club).get(0).getEndTime()).isEqualTo(LocalTime.of(1, 0));
    }

    @Test
    public void sameStartAndEndTimeIsRefused() throws Exception {
        Student president = saveStudent("910000033", "Pat", "end.same@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(post("/clubs/" + club.getClubID() + "/events")
                        .param("title", "Zero Minutes").param("eventDate", LocalDate.now().plusDays(3).toString())
                        .param("eventTime", "18:00").param("endTime", "18:00").param("location", "CUE 203")
                        .with(as(president)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.endTime").value("End time must be after the start time"));

        assertThat(eventRepository.findByClub(club)).isEmpty();
    }

    /**
     * Opens a page as a student and checks it loaded.
     *
     * @param url     the page
     * @param student the signed-in student
     * @return the page's HTML
     */
    private String getPage(String url, Student student) throws Exception {
        return mockMvc.perform(get(url).with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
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
        Club club = new Club("Events Test Club", AreaOfInterest.GAMING, "A club for testing the event pages", null,
                null, "events.test@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        for (Student member : members) {
            club.addMember(member, ClubRole.REGULARMEMBER);
        }
        club.approve();
        return clubRepository.save(club);
    }

    private Event saveEvent(Club club, Student creator, String title, LocalDate date) {
        Event event = new Event();
        event.setTitle(title);
        event.setEventDate(date);
        event.setEventTime(LocalTime.of(18, 0));
        event.setLocation("CUE 203");
        event.setClub(club);
        event.setCreatedBy(creator);
        return eventRepository.save(event);
    }
}
