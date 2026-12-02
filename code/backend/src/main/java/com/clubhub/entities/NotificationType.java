package com.clubhub.entities;

// What a notification is about (FR-005-01 to FR-005-05), each with a short label the notifications page can show
public enum NotificationType {
    EVENT_CREATED("New event"),
    CLUB_APPROVED("Club approved"),
    CLUB_REJECTED("Club rejected"),
    CLUB_DELETED("Club deleted"),
    JOIN_REQUESTED("Join request"),
    JOIN_ACCEPTED("Request accepted"),
    JOIN_REJECTED("Request declined"),
    MEMBER_ADDED("Added to a club"),
    MEMBER_REMOVED("Removed from a club"),
    ROLE_CHANGED("New role");

    private final String label;

    NotificationType(String label) {
        this.label = label;
    }

    // The short label, e.g. "New event"
    public String getLabel() {
        return this.label;
    }
}
