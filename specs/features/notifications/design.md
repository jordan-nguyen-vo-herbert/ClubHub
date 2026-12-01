# Feature Design

## Related Requirements
FR-005-01 to FR-005-09, NFR-005-01 to NFR-005-05 (see `requirements.md`)

## UML Diagrams

The diagrams are written in Mermaid, which GitHub draws directly in this file.

### Sequence: an officer creates an event

```mermaid
sequenceDiagram
    actor Officer
    participant EC as EventController
    participant Events as EventRepository
    participant NS as NotificationService
    participant Members as MemberRepository
    participant Notes as NotificationRepository

    Officer->>EC: POST /clubs/{clubID}/events (title, date, time, location)
    EC->>EC: requireManager(club, principal)
    EC->>Events: save(event)
    EC->>NS: notifyMembers(club, EVENT_CREATED, message, link)
    NS->>Members: findByClub(club)
    Members-->>NS: every member
    NS->>Notes: saveAll(one Notification per member)
    EC-->>Officer: HTTP 201 with the event ID
```

### Sequence: a student reads a notification

```mermaid
sequenceDiagram
    actor Student
    participant NC as NotificationController
    participant Notes as NotificationRepository

    Student->>NC: GET /notifications
    NC->>Notes: findByRecipientIdOrderByCreatedAtDesc(student ID)
    NC-->>Student: notifications.html with the list and the unread count
    Student->>NC: POST /notifications/{id}/read
    NC->>Notes: findByIdAndRecipientId(id, student ID)
    alt Not this student's notification
        NC-->>Student: HTTP 404
    else Theirs
        NC->>Notes: save(notification marked read)
        NC-->>Student: Redirect to its link, or to /notifications
    end
```

### Class diagram: new and changed classes

```mermaid
classDiagram
    class NotificationType {
        <<enumeration>>
        EVENT_CREATED
        CLUB_APPROVED
        CLUB_REJECTED
        CLUB_DELETED
        JOIN_REQUESTED
        JOIN_ACCEPTED
        JOIN_REJECTED
        MEMBER_ADDED
        MEMBER_REMOVED
        ROLE_CHANGED
        +getLabel() String
    }
    class Notification {
        -Long id
        -Student recipient
        -NotificationType type
        -String message
        -String link
        -Instant createdAt
        -boolean read
        +markRead() void
    }
    class NotificationRepository {
        <<interface>>
        +findByRecipientIdOrderByCreatedAtDesc(Long) List
        +findByIdAndRecipientId(Long, Long) Optional
        +countByRecipientIdAndReadFalse(Long) long
    }
    class NotificationService {
        +eventCreated(Club, Event) void
        +clubApproved(Club) void
        +clubRejected(Club) void
        +clubDeleted(Club) void
        +joinRequested(Club, Student) void
        +joinAccepted(Club, Student) void
        +joinRejected(Club, Student) void
        +memberAdded(Club, Student) void
        +memberRemoved(Club, Student) void
        +roleChanged(Club, Member) void
        +notifyStudent(Student, NotificationType, String, String) void
        +notifyMembers(Club, NotificationType, String, String) void
        +notifyOfficers(Club, NotificationType, String, String) void
    }
    class NotificationController {
        +notifications(ClubHubPrincipal, Model) String
        +markRead(Long, ClubHubPrincipal) String
        +markAllRead(ClubHubPrincipal) String
    }
    class UnreadNotificationsAdvice {
        +unreadNotificationCount(ClubHubPrincipal) long
    }
    class EventController
    class AdminController
    class ClubController
    class Student

    Notification --> NotificationType
    Notification --> Student : recipient
    NotificationService --> NotificationRepository
    NotificationController --> NotificationRepository
    UnreadNotificationsAdvice --> NotificationRepository
    EventController --> NotificationService
    AdminController --> NotificationService
    ClubController --> NotificationService
```

## Design Notes

- **Main classes or components:**
  - `NotificationType` (new, `entities`): what a notification is about, each with a short label such as "New event".
  - `Notification` and `NotificationRepository` (new): one stored notification for one student.
  - `NotificationService` (new, `service`): the one place notifications are created. It is the project's first service class: three controllers send notifications, so the code that builds and saves them lives in one place instead of three.
  - `NotificationController` (new): the student's notification list and marking them read.
  - `UnreadNotificationsAdvice` (new, `controller`): adds the unread count to every page's model, for the header (FR-005-09).
  - `NotificationResponse` (new, `dto`): what the notifications page shows.
  - `EventController`, `AdminController`, `ClubController` and `SecurityConfig` (changed).
- **Responsibilities:**
  - Each controller calls `NotificationService` right after its action has succeeded, never before, so a refused or failed action sends nothing. The service has one method per situation (`eventCreated`, `clubRejected` and so on), so every message's wording lives in one file; they are built on `notifyStudent`, `notifyMembers` and `notifyOfficers`. The one exception to "after": a club's members are notified just before it is deleted, while they can still be found, in the same transaction, so a failed delete rolls the notifications back too.
  - A notification stores its message and link as text, and only the student it is for as a link to another table. Deleting a club therefore never trips over notifications that mention it (NFR-005-03), and the members of a deleted club are notified before it is deleted.
  - `NotificationController` only reads and changes notifications through `findByIdAndRecipientId`, with the student ID from the sign-in, so another student's notification is simply "not found" (NFR-005-01).
  - Marking a notification read redirects to its link only if the link is a path inside ClubHub (it starts with a single `/`). Links are written by the server, so this is a safety net against ever redirecting outside the app.
- **Notifications sent (FR-005-01 to FR-005-05):**

  | When | Who | Message | Link |
  |---|---|---|---|
  | An officer creates an event | Every member | "New event in {club}: {title} on {Dec 15, 2026} at {6:00 PM}, {location}." | `/clubs/{clubID}` |
  | The administrator approves a club | Founder | "Your club {club} was approved. Every student can now find it." | `/clubs/{clubID}` |
  | The administrator rejects a club | Founder | "Your club {club} was rejected: {reason}" | `/clubs/mine` |
  | The administrator deletes a club | Every member | "{club} was deleted by an administrator." | none |
  | A student requests to join | Each officer | "{student} asked to join {club}." | `/clubs/{clubID}/members` |
  | A join request is accepted | The student who asked | "Your request to join {club} was accepted." | `/clubs/{clubID}` |
  | A join request is rejected | The student who asked | "Your request to join {club} was declined." | `/clubs/{clubID}` |
  | A student is added to a club | That student | "You were added to {club}." | `/clubs/{clubID}` |
  | A student is removed from a club | That student | "You were removed from {club}." | `/clubs/{clubID}` |
  | The administrator changes a role | That member, and a President moved to Vice President | "You are now {role} of {club}." | `/clubs/{clubID}` |

- **Important interactions (fixed names for front-end and test work):**

  | What | Name or URL |
  |---|---|
  | Notifications page | `GET /notifications`, template `notifications.html`, title "Notifications - ClubHub" |
  | Notifications on the page | `${notifications}`, a list of `NotificationResponse`: `id`, `type`, `label`, `message`, `link` (may be null), `createdAt`, `read`, newest first |
  | Unread count on the page | `${unreadCount}` |
  | Mark one read | `POST /notifications/{id}/read`, then redirect to its link, or to `/notifications` if it has none |
  | Mark all read | `POST /notifications/read-all`, then redirect to `/notifications` |
  | Unread count on every page | `${unreadNotificationCount}`, 0 when signed out or for the administrator, so the header can show a badge |
  | Who can use them | `hasRole('STUDENT')`; the administrator gets 403 |

- **Front-end changes this feature needs (not part of FR-005.2):**
  - `templates/notifications.html` (new). Until it exists, `/notifications` gives a server error; marking read already works.
  - `fragments/nav.html`: a "Notifications" link for `hasRole('STUDENT')`, with `${unreadNotificationCount}` as a badge when it is above 0.
- **Assumptions:**
  - Decided in this spec, as `tech-stack.md` asked: in-app notifications, not email. `mission.md` and `roadmap.md` still say "Email notifications" and "every club member gets an email"; they need a one-line update to match.
  - Database: the `notification` table is added by `ddl-auto: update` on local PostgreSQL, by `create-drop` on H2 in the tests, and needs `SPRING_JPA_HIBERNATE_DDL_AUTO=update` on a deployed database, like the rest of ClubHub.
  - Notifications are kept until a future feature deletes them; there's no limit or cleanup yet.
  - Not in this feature: email, push notifications, notifications for the administrator, notification settings, and deleting notifications.
