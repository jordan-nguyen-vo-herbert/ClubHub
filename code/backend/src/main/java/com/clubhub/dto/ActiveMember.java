package com.clubhub.dto;

/**
 * Someone who came to the club's events, for "Most active" on the analytics dashboard.
 * Guests are listed too, since a guest who keeps coming is someone worth inviting to join.
 */
public record ActiveMember(
        String name,
        long eventsAttended,
        boolean guest) {
}
