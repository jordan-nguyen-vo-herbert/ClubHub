package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;
import com.clubhub.support.WithMockAdmin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-011-09 Administrator and signed-out visitors (NFR-011-04, FR-009-15, FR-010-05). The administrator has no student
 * profile, so SecurityConfig refuses the three URLs with 403. A signed-out visitor is sent to sign in.
 */
public class AdministratorAndSignedOutTest extends MyClubsTestBase {

    @Test
    @WithMockAdmin
    @DisplayName("TC-011-09 Administrator is refused My Clubs, leaving and handing over (steps 1 and 2)")
    public void administratorIsRefused() throws Exception {
        mockMvc.perform(get("/my-clubs")).andExpect(status().isForbidden());
        mockMvc.perform(post("/clubs/" + chessClub.getClubID() + "/leave").with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/clubs/" + chessClub.getClubID() + "/transfer").with(csrf())
                        .param("studentNumber", priya.getStudentNumber()))
                .andExpect(status().isForbidden());

        assertThat(roleOf(butch, chessClub)).isEqualTo(ClubRole.PRESIDENT);
        assertThat(roleOf(priya, chessClub)).isEqualTo(ClubRole.TREASURER);
    }

    @Test
    @DisplayName("TC-011-09 Signed-out visitor is sent to sign in (step 3)")
    public void signedOutVisitorIsSentToSignIn() throws Exception {
        mockMvc.perform(get("/my-clubs")).andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(post("/clubs/" + hikingClub.getClubID() + "/leave").with(csrf()))
                .andExpect(redirectedUrlPattern("**/login"));

        assertThat(roleOf(priya, hikingClub)).isEqualTo(ClubRole.REGULARMEMBER);
    }
}
