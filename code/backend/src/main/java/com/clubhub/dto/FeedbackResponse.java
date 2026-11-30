package com.clubhub.dto;

import java.time.Instant;

import com.clubhub.entities.FeedbackCategory;

// One piece of feedback on the administrator's feedback page (FR-009-14), built by AdminController
// Only the sender's name and email, not the whole Student entity (which has the password)
public record FeedbackResponse(
    Long id,
    FeedbackCategory category,
    String message,
    String senderName,
    String senderEmail,
    Instant submittedAt
) {}
