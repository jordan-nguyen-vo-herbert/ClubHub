package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-011-08 Only the President can hand over the presidency (NFR-011-01, NFR-004-01). Only the President's tile has
 * the form, so the requests are sent directly, the way a student could send them without the page.
 */
public class OnlyPresidentHandsOverTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-08 Only the President can hand over the presidency")
    public void anyoneButThePresidentIsRefused() throws Exception {
        // Priya, Treasurer of Chess Club, sends Priya's own WSU ID to become President
        transfer(chessClub, priya, priya.getStudentNumber()).andExpect(status().isForbidden());
        // A Regular Member (Priya in Hiking Club) and a student who isn't a member (Alex) are refused the same way
        transfer(hikingClub, priya, priya.getStudentNumber()).andExpect(status().isForbidden());
        transfer(chessClub, alex, alex.getStudentNumber()).andExpect(status().isForbidden());

        assertThat(roleOf(butch, chessClub)).isEqualTo(ClubRole.PRESIDENT);
        assertThat(roleOf(priya, chessClub)).isEqualTo(ClubRole.TREASURER);
        assertThat(roleOf(sam, hikingClub)).isEqualTo(ClubRole.PRESIDENT);
        assertThat(roleOf(priya, hikingClub)).isEqualTo(ClubRole.REGULARMEMBER);
        assertThat(roleOf(alex, chessClub)).isNull();
    }
}
