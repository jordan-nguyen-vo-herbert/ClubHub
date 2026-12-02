package com.clubhub.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Notification;
import com.clubhub.entities.NotificationType;
import com.clubhub.entities.Student;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.NotificationRepository;

import org.springframework.stereotype.Service;

// The one place in-app notifications are created, FR-005.2 (specs/features/notifications/)
// EventController, AdminController and ClubController each call it right after their action has succeeded, so a
// refused or failed action sends nothing. Every message's wording lives here, matching the table in design.md.
// Nothing is emailed: each notification is a row in ClubHub's own database (NFR-005-02)
@Service
public class NotificationService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US); // e.g. Dec 15, 2026
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US); // e.g. 6:00 PM

    private final NotificationRepository notificationRepository;
    private final MemberRepository memberRepository;

    public NotificationService(NotificationRepository notificationRepository, MemberRepository memberRepository) { // Spring passes both in automatically
        this.notificationRepository = notificationRepository;
        this.memberRepository = memberRepository;
    }

    // An officer created an event: every member, the creator too (FR-005-01)
    public void eventCreated(Club club, Event event) {
        notifyMembers(club, NotificationType.EVENT_CREATED,
                "New event in " + club.getClubName() + ": " + event.getTitle() + " on " + event.getEventDate().format(DATE)
                        + " at " + event.getEventTime().format(TIME) + ", " + event.getLocation() + ".",
                clubPage(club));
    }

    // The administrator approved a club: its founder (FR-005-02)
    public void clubApproved(Club club) {
        notifyStudent(club.getFounder(), NotificationType.CLUB_APPROVED,
                "Your club " + club.getClubName() + " was approved. Every student can now find it.", clubPage(club));
    }

    // The administrator rejected a club: its founder, with the reason (FR-005-02)
    public void clubRejected(Club club) {
        notifyStudent(club.getFounder(), NotificationType.CLUB_REJECTED,
                "Your club " + club.getClubName() + " was rejected: " + club.getRejectionReason(), "/clubs/mine");
    }

    // The administrator is about to delete a club: every member it has, with no link because the page is going (FR-005-03)
    // Called before the club is deleted, while its members can still be found
    public void clubDeleted(Club club) {
        notifyMembers(club, NotificationType.CLUB_DELETED, club.getClubName() + " was deleted by an administrator.", null);
    }

    // A student asked to join: each officer of the club (FR-005-04)
    public void joinRequested(Club club, Student student) {
        notifyOfficers(club, NotificationType.JOIN_REQUESTED,
                fullName(student) + " asked to join " + club.getClubName() + ".", "/clubs/" + club.getClubID() + "/members");
    }

    // A join request was accepted: the student who asked (FR-005-04)
    public void joinAccepted(Club club, Student student) {
        notifyStudent(student, NotificationType.JOIN_ACCEPTED,
                "Your request to join " + club.getClubName() + " was accepted.", clubPage(club));
    }

    // A join request was rejected: the student who asked (FR-005-04)
    public void joinRejected(Club club, Student student) {
        notifyStudent(student, NotificationType.JOIN_REJECTED,
                "Your request to join " + club.getClubName() + " was declined.", clubPage(club));
    }

    // An officer or the administrator added a student to a club: that student (FR-005-05)
    public void memberAdded(Club club, Student student) {
        notifyStudent(student, NotificationType.MEMBER_ADDED, "You were added to " + club.getClubName() + ".", clubPage(club));
    }

    // An officer or the administrator removed a student from a club: that student (FR-005-05)
    public void memberRemoved(Club club, Student student) {
        notifyStudent(student, NotificationType.MEMBER_REMOVED, "You were removed from " + club.getClubName() + ".", clubPage(club));
    }

    // The administrator changed a member's role, or moved the previous President to Vice President: that member (FR-005-05)
    public void roleChanged(Club club, Member member) {
        notifyStudent(member.getStudent(), NotificationType.ROLE_CHANGED,
                "You are now " + member.getRole().getRole() + " of " + club.getClubName() + ".", clubPage(club));
    }

    /**
     * Saves one unread notification for one student.
     *
     * @param student the student it's for, nothing is saved if null (a club saved without a founder)
     * @param type    what it's about
     * @param message the text the student reads
     * @param link    a page inside ClubHub, or null
     */
    public void notifyStudent(Student student, NotificationType type, String message, String link) {
        if (student != null) {
            notificationRepository.save(new Notification(student, type, message, link));
        }
    }

    /**
     * Saves the same notification for every member of the club, officers included.
     *
     * @param club    the club whose members are notified
     * @param type    what it's about
     * @param message the text each member reads
     * @param link    a page inside ClubHub, or null
     */
    public void notifyMembers(Club club, NotificationType type, String message, String link) {
        List<Notification> notifications = new ArrayList<>();
        for (Member member : memberRepository.findByClub(club)) {
            notifications.add(new Notification(member.getStudent(), type, message, link));
        }
        notificationRepository.saveAll(notifications);
    }

    /**
     * Saves the same notification for each officer of the club, every role except Regular Member (FR-009-12).
     *
     * @param club    the club whose officers are notified
     * @param type    what it's about
     * @param message the text each officer reads
     * @param link    a page inside ClubHub, or null
     */
    public void notifyOfficers(Club club, NotificationType type, String message, String link) {
        List<Notification> notifications = new ArrayList<>();
        for (Member member : memberRepository.findByClub(club)) {
            if (member.getRole().isOfficer()) {
                notifications.add(new Notification(member.getStudent(), type, message, link));
            }
        }
        notificationRepository.saveAll(notifications);
    }

    private static String clubPage(Club club) {
        return "/clubs/" + club.getClubID();
    }

    private static String fullName(Student student) {
        return student.getFirstName() + " " + student.getLastName();
    }
}
