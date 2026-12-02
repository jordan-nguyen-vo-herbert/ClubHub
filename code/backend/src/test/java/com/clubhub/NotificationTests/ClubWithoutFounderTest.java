package com.clubhub.NotificationTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubStatus;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.support.WithMockAdmin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * A club with no founder (founder_id is empty, as in a club saved before founders were recorded) can still be
 * approved or rejected, and nobody is notified: NotificationService.notifyStudent skips a null student (FR-005-02).
 * Without that check, saving a notification with no recipient would fail and take the review down with it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
@WithMockAdmin
public class ClubWithoutFounderTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    // A pending club saved with null as its founder, and so with no members either
    private Club pendingClubWithoutFounder(String name) {
        return clubRepository.save(new Club(name, AreaOfInterest.GAMING, "A club with no founder", null, null,
                "club.contact@wsu.edu", null));
    }

    @Test
    public void approvingAClubWithoutAFounderNotifiesNobody() throws Exception {
        Club club = pendingClubWithoutFounder("Founderless Approved Club");
        long before = notificationRepository.count();

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/approve").with(csrf()))
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("success", "Approved Founderless Approved Club."));

        assertThat(clubRepository.findById(club.getClubID()).orElseThrow().getStatus()).isEqualTo(ClubStatus.APPROVED);
        assertThat(notificationRepository.count()).isEqualTo(before);
    }

    @Test
    public void rejectingAClubWithoutAFounderNotifiesNobody() throws Exception {
        Club club = pendingClubWithoutFounder("Founderless Rejected Club");
        long before = notificationRepository.count();

        mockMvc.perform(post("/admin/clubs/" + club.getClubID() + "/reject").with(csrf())
                        .param("reason", "A club with the same purpose already exists."))
                .andExpect(redirectedUrl("/admin/clubs"))
                .andExpect(flash().attribute("success", "Rejected Founderless Rejected Club."));

        Club rejected = clubRepository.findById(club.getClubID()).orElseThrow();
        assertThat(rejected.getStatus()).isEqualTo(ClubStatus.REJECTED);
        assertThat(rejected.getRejectionReason()).isEqualTo("A club with the same purpose already exists.");
        assertThat(notificationRepository.count()).isEqualTo(before);
    }
}
