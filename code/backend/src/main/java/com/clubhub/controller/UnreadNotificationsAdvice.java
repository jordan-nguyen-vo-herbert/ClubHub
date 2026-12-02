package com.clubhub.controller;

import com.clubhub.repository.NotificationRepository;
import com.clubhub.security.ClubHubPrincipal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

// Adds the signed-in student's unread notification count to every page, so the shared header can show a badge
// (FR-005-09). Spring runs this before every request handled by any controller
@ControllerAdvice
public class UnreadNotificationsAdvice {
    private final NotificationRepository notificationRepository;

    public UnreadNotificationsAdvice(NotificationRepository notificationRepository) { // Spring passes in the repository automatically
        this.notificationRepository = notificationRepository;
    }

    // Available in every template as ${unreadNotificationCount}: 0 when signed out or for the administrator,
    // who has no student profile and so no notifications
    @ModelAttribute("unreadNotificationCount")
    public long unreadNotificationCount(@AuthenticationPrincipal ClubHubPrincipal principal) {
        if (principal == null || principal.getStudentId() == null) {
            return 0;
        }
        return notificationRepository.countByRecipientIdAndReadFalse(principal.getStudentId());
    }
}
