package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * TC-011-05 President cannot leave (FR-011-07, NFR-011-03). Butch is the President of Chess Club. The President's tile
 * has no "Leave club" button, so the request is sent directly.
 */
public class PresidentCannotLeaveTest extends MyClubsTestBase {

    private static final String MESSAGE = "Make another member President before you leave Chess Club.";

    @Test
    @DisplayName("TC-011-05 President cannot leave")
    public void presidentIsAskedToHandOverFirst() throws Exception {
        MvcResult refused = leave(chessClub, butch)
                .andExpect(redirectedUrl("/my-clubs"))
                .andExpect(flash().attribute("error", MESSAGE))
                .andReturn();

        assertThat(followRedirect(refused, butch)).contains(MESSAGE);
        assertThat(roleOf(butch, chessClub)).isEqualTo(ClubRole.PRESIDENT);
    }
}
