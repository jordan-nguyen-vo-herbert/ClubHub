package com.clubhub.dto;

/**
 * A student who came to an event without being a member of the club, shown under Guests when taking attendance.
 */
public record GuestAttendance(
        Long studentId,
        String firstName,
        String lastName,
        String studentNumber) {
}
