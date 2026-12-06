package com.clubhub.dto;

import java.time.LocalDate;

/**
 * Attendance for one event on the analytics dashboard: how many members came out of how many were recorded,
 * plus any guests who aren't in the club.
 */
public record EventAttendance(
        Long eventID,
        String title,
        LocalDate eventDate,
        long present,
        long recorded,
        long guests) {

    /**
     * Everyone who came, members and guests, which is what the bar chart shows.
     *
     * @return members present plus guests
     */
    public long total() {
        return present + guests;
    }
}
