package com.clubhub.MyClubsTests;

import com.clubhub.dto.MyClubResponse;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TC-011-01 Student sees their clubs and their role in each (FR-011-01, FR-011-02, FR-011-03). Priya is Treasurer of
 * Chess Club, a Regular Member of Hiking Club, and President of Robotics Club, which is still pending.
 */
public class StudentSeesTheirClubsTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-01 Student sees their clubs and their role in each")
    public void studentSeesATileForEachApprovedClubWithTheirRole() throws Exception {
        List<MyClubResponse> tiles = tilesFor(priya);

        // Sorted by name, and no tile for the pending club
        assertThat(tiles).extracting(MyClubResponse::clubName).containsExactly("Chess Club", "Hiking Club");
        assertThat(tiles).extracting(MyClubResponse::roleLabel).containsExactly("Officer: Treasurer", "Member");
        assertThat(tiles).extracting(MyClubResponse::memberCount).containsExactly(2L, 2L);
        assertThat(tiles).extracting(MyClubResponse::area).containsExactly("Gaming", "Sports & Recreation");
        assertThat(tiles.get(0).description()).isEqualTo(chessClub.getDescription());

        String page = pageFor(priya);
        assertThat(tile(page, "Chess Club")).contains("href=\"/clubs/" + chessClub.getClubID() + "\"", "Gaming",
                chessClub.getDescription(), "2 members", ">Officer: Treasurer<");
        assertThat(tile(page, "Hiking Club")).contains("href=\"/clubs/" + hikingClub.getClubID() + "\"",
                hikingClub.getDescription(), "2 members", ">Member<");
        assertThat(page).doesNotContain("Robotics Club");
    }
}
