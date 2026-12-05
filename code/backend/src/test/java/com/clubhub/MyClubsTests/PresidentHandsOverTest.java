package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * TC-011-06 President hands over the presidency (FR-011-08, NFR-011-03). Butch, the President of Chess Club, makes
 * Priya, its Treasurer, President by WSU ID.
 */
public class PresidentHandsOverTest extends MyClubsTestBase {

    private static final String MESSAGE = "Priya Patel is now President of Chess Club. You are now Vice President.";

    @Test
    @DisplayName("TC-011-06 President hands over the presidency")
    public void presidentHandsOverAndBecomesVicePresident() throws Exception {
        MvcResult handedOver = transfer(chessClub, butch, priya.getStudentNumber())
                .andExpect(redirectedUrl("/my-clubs"))
                .andExpect(flash().attribute("success", MESSAGE))
                .andReturn();

        // Butch's tile now shows the new role, and "Leave club" in place of the handover form
        String page = followRedirect(handedOver, butch);
        assertThat(page).contains(MESSAGE);
        assertThat(tile(page, "Chess Club")).contains(">Officer: Vice President<", "Leave club")
                .doesNotContain("Make President");

        assertThat(roleOf(priya, chessClub)).isEqualTo(ClubRole.PRESIDENT);
        assertThat(roleOf(butch, chessClub)).isEqualTo(ClubRole.VICEPRESIDENT);
        // Still exactly one President (NFR-011-03)
        assertThat(memberRepository.findByClub(chessClub)).extracting(Member::getRole)
                .containsOnlyOnce(ClubRole.PRESIDENT);
        assertThat(notificationsOf(priya)).containsExactly("You are now President of Chess Club.");
        assertThat(notificationsOf(butch)).containsExactly("You are now Vice President of Chess Club.");
    }
}
