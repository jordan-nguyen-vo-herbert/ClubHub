package com.clubhub.RoleTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class ClubEventsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private EventRepository eventRepository;

    private Student saveStudent(String number, String email) {
        return studentRepository.save(new Student(
                number, "Test", "Student", email,
                "Computer Science", null, null, "password"
        ));
    }

    private Club createClub(Student founder, boolean approved) {
        Club club = new Club(
                "Events Test Club",
                AreaOfInterest.GAMING,
                "Club for event tests",
                null, null,
                "events.test@wsu.edu",
                founder
        );

        if (approved) {
            club.approve();
        }

        return clubRepository.save(club);
    }

    private Event createEvent(
            Club club, Student creator, String title, LocalDate date) {

        Event event = new Event();
        event.setTitle(title);
        event.setEventDate(date);
        event.setEventTime(LocalTime.of(18, 0));
        event.setLocation("CUE 203");
        event.setClub(club);
        event.setCreatedBy(creator);

        return eventRepository.save(event);
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    @Test
    public void approvedClubEventsAreReturnedInDateOrder() throws Exception {
        Student founder = saveStudent("910000001", "events.approved@wsu.edu");
        Club club = createClub(founder, true);

        createEvent(club, founder, "Later Event", LocalDate.now().plusDays(10));
        createEvent(club, founder, "Earlier Event", LocalDate.now().plusDays(2));

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events")
                        .with(as(founder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Earlier Event"))
                .andExpect(jsonPath("$[1].title").value("Later Event"));
    }

    @Test
    public void anotherStudentCannotViewPendingClubEvents() throws Exception {
        Student founder = saveStudent("910000002", "events.pending.founder@wsu.edu");
        Student otherStudent = saveStudent("910000003", "events.pending.other@wsu.edu");
        Club club = createClub(founder, false);

        createEvent(club, founder, "Pending Club Event", LocalDate.now().plusDays(2));

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events")
                        .with(as(otherStudent)))
                .andExpect(status().isNotFound());
    }

    @Test
    public void founderCanViewPendingClubEvents() throws Exception {
        Student founder = saveStudent("910000004", "events.pending.founder2@wsu.edu");
        Club club = createClub(founder, false);

        createEvent(club, founder, "Founder's Event", LocalDate.now().plusDays(2));

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events")
                        .with(as(founder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Founder's Event"));
    }

    @Test
    @WithMockAdmin
    public void administratorCanViewPendingClubEvents() throws Exception {
        Student founder = saveStudent("910000005", "events.pending.admin@wsu.edu");
        Club club = createClub(founder, false);

        createEvent(club, founder, "Admin Visible Event", LocalDate.now().plusDays(2));

        mockMvc.perform(get("/clubs/" + club.getClubID() + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Admin Visible Event"));
    }
}