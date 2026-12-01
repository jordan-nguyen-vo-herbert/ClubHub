package com.clubhub.dto;

import java.time.Instant;

import com.clubhub.entities.NotificationType;

// One notification on the notifications page (FR-005-07), built by NotificationController
// label is the type's short name, e.g. "New event"; link is null when there's no page to go to
public record NotificationResponse(
    Long id,
    NotificationType type,
    String label,
    String message,
    String link,
    Instant createdAt,
    boolean read
) {}
