package com.clubhub.MyClubsTests;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TC-011-02 Student who is in no clubs (FR-011-01). Alex has a student profile but isn't a member of any club.
 */
public class StudentInNoClubsTest extends MyClubsTestBase {

    @Test
    @DisplayName("TC-011-02 Student who is in no clubs")
    public void studentInNoClubsSeesTheEmptyState() throws Exception {
        assertThat(tilesFor(alex)).isEmpty();

        // The search link is in the header too, so look in the page's own content
        String content = section(pageFor(alex));
        assertThat(content).contains("You are not in any clubs yet.", "href=\"/clubs/search\"");
        assertThat(content).doesNotContain("<article");
    }
}
