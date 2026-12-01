package com.clubhub.repository;

import com.clubhub.entities.Notification;
import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;

// Every query takes the recipient's student ID, so a student can only ever reach their own notifications (NFR-005-01)
// Spring writes the queries from the method names, names must match Notification's fields
public interface NotificationRepository extends CrudRepository<Notification, Long> {
    // The notifications page, newest first (FR-005-07)
    List<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);

    // One notification, only if it belongs to this student, otherwise nothing (FR-005-08)
    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    // The unread count for the header badge and the notifications page (FR-005-07, FR-005-09)
    long countByRecipientIdAndReadFalse(Long recipientId);

    // "Mark all as read" (FR-005-08)
    List<Notification> findByRecipientIdAndReadFalse(Long recipientId);
}
