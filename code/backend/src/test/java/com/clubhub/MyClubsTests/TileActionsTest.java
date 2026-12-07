package com.clubhub.MyClubsTests;

import com.clubhub.entities.ClubRole;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TC-011-10 Tiles show the actions that fit the role (FR-011-05, FR-011-03). Butch is the President of Chess Club,
 * Priya its Treasurer and Alex a Regular Member. The requests render the real myClubsDashboard.html, so a broken
 * template fails this test too.
 */
public class TileActionsTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-10 Tiles show the actions that fit the role")
    public void eachTileShowsTheActionsForTheRole() throws Exception {
        addMember(chessClub, alex, ClubRole.REGULARMEMBER);
        String club = "/clubs/" + chessClub.getClubID();

        String butchsTile = tile(pageFor(butch), "Chess Club");
        assertThat(butchsTile).contains(">Officer: President<", "Manage members", "href=\"" + club + "/members\"",
                        "Make President", "action=\"" + club + "/transfer\"", "name=\"studentNumber\"",
                        "onsubmit=\"return confirm(")
                .doesNotContain("Leave club");

        String priyasTile = tile(pageFor(priya), "Chess Club");
        assertThat(priyasTile).contains(">Officer: Treasurer<", "Manage members", "href=\"" + club + "/members\"",
                        "Leave club", "action=\"" + club + "/leave\"", "onsubmit=\"return confirm(")
                .doesNotContain("Make President");

        String alexsTile = tile(pageFor(alex), "Chess Club");
        assertThat(alexsTile).contains(">Member<", "Leave club", "action=\"" + club + "/leave\"")
                .doesNotContain("Manage members", "Make President");

        // th:action adds the CSRF token to every form (FR-010)
        assertThat(butchsTile).contains("name=\"_csrf\"");
        assertThat(alexsTile).contains("name=\"_csrf\"");
    }
}
