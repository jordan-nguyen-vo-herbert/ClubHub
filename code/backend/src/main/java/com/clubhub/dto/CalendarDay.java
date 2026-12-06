package com.clubhub.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * One square on the events calendar. Days from the months before and after are kept so every week has
 * seven squares; inMonth lets the page grey them out.
 */
public record CalendarDay(
        LocalDate date,
        boolean inMonth,
        boolean today,
        List<EventResponse> events) {
}
