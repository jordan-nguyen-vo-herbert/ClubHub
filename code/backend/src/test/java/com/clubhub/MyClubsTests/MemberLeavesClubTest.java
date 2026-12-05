package com.clubhub.MyClubsTests;

import com.clubhub.dto.MyClubResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * TC-011-04 Member leaves a club (FR-011-06, NFR-011-02). Priya is a Regular Member of Hiking Club, whose President is
 * Sam. Hiking Club's member list is still loaded when Priya leaves, the case where Club.members' cascade would save
 * the deleted membership again unless MyClubsController also takes it off the list.
 */
public class MemberLeavesClubTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-04 Member leaves a club")
    public void memberLeavesAndCanAskToJoinAgain() throws Exception {
        // Step 2: Priya clicks "Leave club" on Hiking Club's tile and confirms
        MvcResult left = leave(hikingClub, priya)
                .andExpect(redirectedUrl("/my-clubs"))
                .andExpect(flash().attribute("success", "You left Hiking Club."))
                .andReturn();

        assertThat(followRedirect(left, priya)).contains("You left Hiking Club.");
        assertThat(tilesFor(priya)).extracting(MyClubResponse::clubName).containsExactly("Chess Club");
        assertThat(roleOf(priya, hikingClub)).isNull();
        // Leaving notifies no one, not even the club's officers (FR-011-06)
        assertThat(notificationsOf(sam)).isEmpty();
        assertThat(notificationsOf(priya)).isEmpty();

        // Step 3: Priya can ask to join again
        mockMvc.perform(post("/clubs/" + hikingClub.getClubID() + "/request").with(csrf()).with(as(priya)))
                .andExpect(redirectedUrl("/clubs/" + hikingClub.getClubID()))
                .andExpect(flash().attribute("success", "Your membership request has been submitted!"));
    }
}
