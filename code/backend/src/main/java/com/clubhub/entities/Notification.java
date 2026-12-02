package com.clubhub.entities;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

// One in-app notification for one student, stored in ClubHub's own database and never emailed (FR-005-06, NFR-005-02)
// The message and link are stored as text, not as links to a club or event, so deleting a club never trips over
// the notifications that mention it (NFR-005-03). NotificationService creates them
@Entity
public class Notification {
    // Longest message the column holds, the messages in specs/features/notifications/design.md are far shorter
    public static final int MAX_MESSAGE_LENGTH = 500;

    @Id
    @GeneratedValue(strategy=GenerationType.AUTO)
    private Long id;
    // The student it's for, the only person who can see or change it (NFR-005-01)
    @ManyToOne
    @JoinColumn(name = "recipient_id", nullable = false)
    private Student recipient;
    // EnumType.STRING stores the name ("EVENT_CREATED"), not the position, so reordering the enum is safe
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;
    @Column(length = MAX_MESSAGE_LENGTH, nullable = false) // default is only 255
    private String message;
    // A page inside ClubHub to go to, e.g. "/clubs/3", or null when there isn't one (a deleted club)
    private String link;
    @Column(nullable = false)
    private Instant createdAt;
    // "read" on its own is a keyword in some databases, so the column is is_read
    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    // Usage of default constructor  Java persistence API (JPA)
    protected Notification() {}

    /**
     * Creates an unread notification, timestamped now.
     *
     * @param recipient the student it's for
     * @param type      what it's about
     * @param message   the text the student reads, cut to 500 characters if longer
     * @param link      a path inside ClubHub, or null
     */
    public Notification(Student recipient, NotificationType type, String message, String link) {
        this.recipient = recipient;
        this.type = type;
        this.message = message.length() > MAX_MESSAGE_LENGTH ? message.substring(0, MAX_MESSAGE_LENGTH) : message;
        this.link = link;
        this.createdAt = Instant.now();
    }

    // The student marked it as read, or opened it (FR-005-08)
    public void markRead() {
        this.read = true;
    }

    public Long getId() {
        return id;
    }

    public Student getRecipient() {
        return recipient;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    // Returns null when there's no page to go to
    public String getLink() {
        return link;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return read;
    }
}
