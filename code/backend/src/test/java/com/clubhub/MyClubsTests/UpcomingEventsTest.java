package com.clubhub.MyClubsTests;

import com.clubhub.dto.EventResponse;
import com.clubhub.dto.MyClubResponse;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TC-011-03 Tile shows the next three upcoming events (FR-011-04). Chess Club has five events around today, saved out
 * of order so the order on the tile can only come from the query. Hiking Club has none.
 */
public class UpcomingEventsTest extends MyClubsTestBase {

    private static final LocalTime SIX_PM = LocalTime.of(18, 0);

    @Test
    @DisplayName("TC-011-03 Tile shows the next three upcoming events")
    public void tileShowsTheNextThreeEventsSoonestFirst() throws Exception {
        LocalDate today = LocalDate.now(PULLMAN);
        saveEvent(chessClub, "Social", today.plusDays(9), SIX_PM);
        saveEvent(chessClub, "Workshop", today.plusDays(5), SIX_PM);
        saveEvent(chessClub, "Old Meeting", today.minusDays(1), SIX_PM);
        saveEvent(chessClub, "Tournament", today.plusDays(2), SIX_PM);
        saveEvent(chessClub, "Game Night", today, SIX_PM);

        List<MyClubResponse> tiles = tilesFor(priya);
        List<EventResponse> chessEvents = tiles.get(0).upcomingEvents();
        assertThat(chessEvents).extracting(EventResponse::title).containsExactly("Game Night", "Tournament", "Workshop");
        assertThat(chessEvents.get(0).eventDate()).isEqualTo(today);
        assertThat(chessEvents.get(0).eventTime()).isEqualTo(SIX_PM);
        assertThat(chessEvents.get(0).location()).isEqualTo("CUE 203");
        assertThat(tiles.get(1).upcomingEvents()).isEmpty();

        String page = pageFor(priya);
        assertThat(tile(page, "Chess Club"))
                .contains("Game Night", "Tournament", "Workshop", "6:00 PM", "CUE 203",
                        today.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)))
                .doesNotContain("Old Meeting", "Social", "No upcoming events.");
        assertThat(tile(page, "Hiking Club")).contains("No upcoming events.");
    }
}
