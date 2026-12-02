package com.clubhub.controller;

import com.clubhub.dto.NotificationResponse;
import com.clubhub.entities.Notification;
import com.clubhub.repository.NotificationRepository;
import com.clubhub.security.ClubHubPrincipal;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

// A student's in-app notifications, FR-005.2 (specs/features/notifications/)
// /notifications is for students only: SecurityConfig refuses the administrator with 403 (NFR-005-04).
// Every query uses the signed-in student's ID, so another student's notification is just "not found" (NFR-005-01).
// The page itself (templates/notifications.html) is front-end work
@Controller // Tells Spring that this handles notification requests and returns Thymeleaf pages
public class NotificationController {
    private final NotificationRepository notificationRepository;

    public NotificationController(NotificationRepository notificationRepository) { // Spring passes in the repository automatically
        this.notificationRepository = notificationRepository;
    }

    @GetMapping("/notifications") // GET: the student opens their notifications (FR-005-07)
    public String notifications(@AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        Long studentID = signedInStudentID(principal);
        List<NotificationResponse> notifications = new ArrayList<>();
        for (Notification notification : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(studentID)) {
            notifications.add(new NotificationResponse(notification.getId(), notification.getType(),
                    notification.getType().getLabel(), notification.getMessage(), notification.getLink(),
                    notification.getCreatedAt(), notification.isRead()));
        }
        model.addAttribute("notifications", notifications); // newest first, available in the template as ${notifications}
        model.addAttribute("unreadCount", notificationRepository.countByRecipientIdAndReadFalse(studentID));
        return "notifications"; // renders templates/notifications.html
    }

    // POST: the student clicks one notification, it's marked read and they go to its page (FR-005-08)
    @PostMapping("/notifications/{notificationID}/read")
    public String markRead(@PathVariable Long notificationID, @AuthenticationPrincipal ClubHubPrincipal principal) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationID, signedInStudentID(principal))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found")); // someone else's, or none
        notification.markRead();
        notificationRepository.save(notification);
        // Only ever a page inside ClubHub: a single leading "/", never "//other.site" (design.md)
        String link = notification.getLink();
        boolean insideClubHub = link != null && link.startsWith("/") && !link.startsWith("//");
        return insideClubHub ? "redirect:" + link : "redirect:/notifications";
    }

    // POST: the student clicks "Mark all as read" (FR-005-08)
    @PostMapping("/notifications/read-all")
    public String markAllRead(@AuthenticationPrincipal ClubHubPrincipal principal) {
        List<Notification> unread = notificationRepository.findByRecipientIdAndReadFalse(signedInStudentID(principal));
        for (Notification notification : unread) {
            notification.markRead();
        }
        notificationRepository.saveAll(unread);
        return "redirect:/notifications";
    }

    // SecurityConfig already turned away everyone but students, so this only fails for a student with no saved profile
    private static Long signedInStudentID(ClubHubPrincipal principal) {
        if (principal == null || principal.getStudentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No profile for the signed-in student");
        }
        return principal.getStudentId();
    }
}
