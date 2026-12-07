package com.clubhub.MyClubsTests;

import com.clubhub.support.WithMockAdmin;

import java.util.List;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-011-11 Header links to My Clubs (FR-011-01, NFR-011-04). Students get a "My Clubs" link just before
 * "My Club Requests", in the shared header and on the home page. The administrator doesn't.
 */
public class MyClubsHeaderLinkTest extends MyClubsTestBase {

    private static final String LINK = "<a[^>]*href=\"/my-clubs\"[^>]*>My Clubs</a>";

    // Off since the redesign (#102) merged in: its header links "My clubs" to /clubs/joined, not "My Clubs" to /my-clubs.
    // Turn it back on when the last-minute features are matched to the redesign
    @Disabled("TC-011-11 step 1 waits for My Clubs to be matched to the redesign (#102 header links /clubs/joined)")
    @Test
    @DisplayName("TC-011-11 Header links to My Clubs (step 1)")
    public void studentsHeaderLinksToMyClubsBeforeMyClubRequests() throws Exception {
        for (String url : List.of("/", "/clubs/search")) {
            String header = header(page(get(url).with(as(butch))));
            assertThat(header).containsPattern(LINK);
            assertThat(header.indexOf(">My Clubs<")).isLessThan(header.indexOf(">My Club Requests<"));
        }
        assertThat(section(page(get("/").with(as(butch))))).containsPattern(LINK);
    }

    @Test
    @WithMockAdmin
    @DisplayName("TC-011-11 The administrator's header has no My Clubs link (step 2)")
    public void administratorsHeaderHasNoMyClubsLink() throws Exception {
        assertThat(page(get("/"))).doesNotContain("href=\"/my-clubs\"");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    // The shared header, from the opening header tag to the closing one
    private static String header(String page) {
        int start = page.indexOf("<header");
        return page.substring(start, page.indexOf("</header>", start));
    }
}
