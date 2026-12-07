package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * TC-011-07 Handover with a WSU ID that can't be used (FR-011-09). Butch, the President of Chess Club, submits
 * "Make President" with a blank WSU ID, one no student has, Alex's (not a member) and Butch's own.
 */
public class HandoverRefusedTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-07 Handover with a WSU ID that can't be used")
    public void unusableWsuIdsAreRefusedOnTheTile() throws Exception {
        refusedWith("", "Please enter a WSU ID.");
        refusedWith(UNUSED_WSU_ID, "No student found with that WSU ID.");
        refusedWith(alex.getStudentNumber(), "This student is not a member of Chess Club.");
        refusedWith(butch.getStudentNumber(), "You are already the President of Chess Club.");

        assertThat(roleOf(butch, chessClub)).isEqualTo(ClubRole.PRESIDENT);
        assertThat(roleOf(priya, chessClub)).isEqualTo(ClubRole.TREASURER);
        assertThat(notificationsOf(butch)).isEmpty();
        assertThat(notificationsOf(priya)).isEmpty();
        assertThat(notificationsOf(alex)).isEmpty();
    }

    // Butch submits "Make President" with this WSU ID. The error comes back on Chess Club's tile, with the WSU ID
    // still in the field
    private void refusedWith(String studentNumber, String message) throws Exception {
        MvcResult refused = transfer(chessClub, butch, studentNumber)
                .andExpect(redirectedUrl("/my-clubs"))
                .andExpect(flash().attribute("transferError", message))
                .andExpect(flash().attribute("transferClubID", chessClub.getClubID()))
                .andExpect(flash().attribute("studentNumber", studentNumber))
                .andReturn();

        assertThat(tile(followRedirect(refused, butch), "Chess Club"))
                .contains(message, "value=\"" + studentNumber + "\"");
    }
}
