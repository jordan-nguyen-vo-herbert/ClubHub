package com.clubhub.RoleTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Attendance;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Student;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.WithMockAdmin;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class AnalyticsControllerTest {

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

    @Autowired
    private AttendanceRepository attendanceRepository;

    private Student saveStudent(String number, String email) {
        return studentRepository.save(new Student(
                number, "Test", "Student", email,
                "Computer Science", null, null, "password"
        ));
    }

    private Club createClub(Student president, Student... members) {
        Club club = new Club(
                "Analytics Test Club",
                AreaOfInterest.GAMING,
                "Club for analytics tests",
                null, null,
                "analytics.test@wsu.edu",
                president
        );

        club.addMember(president, ClubRole.PRESIDENT);

        for (Student member : members) {
            club.addMember(member, ClubRole.REGULARMEMBER);
        }

        club.approve();
        return clubRepository.save(club);
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    private Event createEvent(Club club, Student creator) {
        Event event = new Event();
        event.setTitle("Analytics Test Event");
        event.setEventDate(LocalDate.now().plusDays(1));
        event.setEventTime(LocalTime.of(18, 0));
        event.setLocation("CUE 203");
        event.setClub(club);
        event.setCreatedBy(creator);

        return eventRepository.save(event);
    }

    @Test
    public void analyticsReturnsAttendanceCountsWhenDataExists() throws Exception {
        Student president = saveStudent("900000001", "analytics.president@wsu.edu");
        Student member = saveStudent("900000002", "analytics.member@wsu.edu");

        Club club = createClub(president, member);
        Event event = createEvent(club, president);

        attendanceRepository.save(new Attendance(event, president, true));
        attendanceRepository.save(new Attendance(event, member, false));

        mockMvc.perform(get("/api/clubs/" + club.getClubID() + "/analytics")
                        .with(as(president)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberAttendance").value(1))
                .andExpect(jsonPath("$.nonMemberAttendance").value(0))
                .andExpect(jsonPath("$.totalAttendance").value(1))
                .andExpect(jsonPath("$.totalMembers").value(2))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    public void analyticsReturnsZeroCountsAndMessageWithoutAttendanceData() throws Exception {
        Student president = saveStudent("900000003", "analytics.empty@wsu.edu");
        Student member = saveStudent("900000004", "analytics.empty.member@wsu.edu");

        Club club = createClub(president, member);

        mockMvc.perform(get("/api/clubs/" + club.getClubID() + "/analytics")
                        .with(as(president)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberAttendance").value(0))
                .andExpect(jsonPath("$.nonMemberAttendance").value(0))
                .andExpect(jsonPath("$.totalAttendance").value(0))
                .andExpect(jsonPath("$.totalMembers").value(2))
                .andExpect(jsonPath("$.message")
                        .value("Not enough data to display analytics"));
    }

    @Test
    public void clubOfficerCanViewAnalytics() throws Exception {
        Student president = saveStudent("900000005", "analytics.officer@wsu.edu");
        Club club = createClub(president);

        mockMvc.perform(get("/api/clubs/" + club.getClubID() + "/analytics")
                        .with(as(president)))
                .andExpect(status().isOk());
    }

    @Test
    public void regularMemberCannotViewAnalytics() throws Exception {
        Student president = saveStudent("900000006", "analytics.owner@wsu.edu");
        Student member = saveStudent("900000007", "analytics.regular@wsu.edu");
        Club club = createClub(president, member);

        mockMvc.perform(get("/api/clubs/" + club.getClubID() + "/analytics")
                        .with(as(member)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockAdmin
    public void administratorCanViewAnalytics() throws Exception {
        Student president = saveStudent("900000008", "analytics.admin.club@wsu.edu");
        Club club = createClub(president);

        mockMvc.perform(get("/api/clubs/" + club.getClubID() + "/analytics"))
                .andExpect(status().isOk());
    }
}