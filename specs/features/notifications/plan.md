# Implementation Plan

## Tasks

### FR-005.2 Back End: Email notifications, delivered in-app (#67, Yohann)
- [x] `NotificationType`: the ten types in `design.md`, each with a label
- [x] `Notification`: recipient (a student), type, message (up to 500 characters), link, creation time and read flag, with `markRead()`
- [x] `NotificationRepository`: a student's notifications newest first, one of them by ID and recipient, and their unread count
- [x] `NotificationService`: `notifyStudent`, `notifyMembers` and `notifyOfficers`
- [x] `EventController`: notify every member after an event is created (FR-005-01)
- [x] `AdminController`: notify the founder after approve and reject, every member before a club is deleted, and the member (and a demoted President) after a role change (FR-005-02, FR-005-03, FR-005-05)
- [x] `ClubController`: notify the officers of a join request, the student when it is accepted or rejected, and a student added or removed (FR-005-04, FR-005-05)
- [x] `NotificationController` and `NotificationResponse`: the list, mark one read, mark all read (FR-005-07, FR-005-08)
- [x] `UnreadNotificationsAdvice`: `${unreadNotificationCount}` on every page (FR-005-09)
- [x] `SecurityConfig`: `/notifications` and below for `STUDENT` only (NFR-005-04)
- [x] Tests: one per scenario in `requirements.md`, with the test-only template stand-in extended to `notifications`
- [x] Check by hand against the local PostgreSQL: create an event, approve and reject a club, a join request, and read the notifications as a student

### Front end (TBD)
- [x] `notifications.html`, from the fixed names in `design.md`, with rendered-page tests in `NotificationPageTest`
- [x] `fragments/nav.html` and `index.html`: a "Notifications" link for students, with the unread badge in the header

### Coordination
- [ ] `mission.md` and `roadmap.md`: change "Email notifications" and "every club member gets an email" to in-app notifications, as decided in this spec
- [ ] FR-005.1 (#66): its spec, when written, numbers its requirements after FR-005-09

### Tests
- [ ] `validation.md` for this folder (TBD)
- [ ] Automated tests from `validation.md` (TBD)

## Files to Create or Modify

All paths are under `code/backend/`.

- `src/main/java/com/clubhub/entities/NotificationType.java` (new): the notification types
- `src/main/java/com/clubhub/entities/Notification.java` (new): one stored notification
- `src/main/java/com/clubhub/repository/NotificationRepository.java` (new): the queries
- `src/main/java/com/clubhub/service/NotificationService.java` (new): creates notifications
- `src/main/java/com/clubhub/controller/NotificationController.java` (new): the notifications page and marking read
- `src/main/java/com/clubhub/controller/UnreadNotificationsAdvice.java` (new): the unread count on every page
- `src/main/java/com/clubhub/dto/NotificationResponse.java` (new): what the page shows
- `src/main/java/com/clubhub/controller/EventController.java`, `AdminController.java`, `ClubController.java`: send notifications
- `src/main/java/com/clubhub/security/SecurityConfig.java`: students only
- `src/test/java/com/clubhub/support/AdminTemplateStubs.java`: renamed `MissingTemplateStubs` and extended to `notifications`, then deleted once FR-009.2 and the notifications page added the real templates
- `src/test/java/com/clubhub/NotificationTests/` (new): the tests

## Dependencies

- **Libraries:** none new. No mail library, because nothing is emailed.
- **Features:**
  - FR-005.1 Events (#66): event creation, the trigger in #67.
  - FR-004 Manage Members and FR-009.1 Roles and club approval (#62): the membership and approval actions that also notify.
  - FR-010 User Authentication (#5): the signed-in student who reads their notifications.
- **Work that depends on this feature:**
  - FR-005.3 Front End: Event form and calendar (#68) and the header: the notifications page and badge.
