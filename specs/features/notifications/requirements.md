# Feature Requirements

Notifications (FR-005 Event Management and Notifications, #8), on the board as FR-005.2 Back End: Email notifications (#67). `tech-stack.md` leaves it to this spec to decide how notifications are delivered. **Decision: they are in-app notifications, not email.** ClubHub stores each notification in its own database and shows it to the student inside the app; nothing is sent to an outside mail service. This keeps every notification testable on H2, needs no mail account or password, and works the same locally and once deployed. Besides new events (#67), the same notifications tell students about club approval and rejection and about changes to their memberships.

FR-005.1 Back End: Events (#66) has no spec yet. These requirements are numbered FR-005-01 onward; a later FR-005.1 spec continues after the last number here.

## User Story: US-03

**As a** club president,  
**I need** to schedule an upcoming event,  
**so that** all club members are notified and can attend.

## User Story: US-03.2 (FR-005.2 Back End: Email notifications, #67)

**As a** club member,  
**I need** a notification when my club schedules an event,  
**so that** I can attend.

### Details and Assumptions
- Needs FR-005.1 (events), FR-004 (members) and FR-009.1 (club approval).
- Notifications are in-app messages, stored in ClubHub's database. No email is sent.
- Only students receive notifications. The administrator has no student profile, and already sees every pending club on the review page.

## Functional Requirement: FR-005-01
When an officer creates an event, the system shall notify every member of the club, with the event's title, date, time and location. (FR-005.2)

## Functional Requirement: FR-005-02
When the administrator approves a club, the system shall notify the club's founder that it was approved. When the administrator rejects a club, the system shall notify the founder that it was rejected, with the administrator's reason. (FR-005.2)

## Functional Requirement: FR-005-03
When the administrator deletes a club, the system shall notify every member it had that the club was deleted. (FR-005.2)

## Functional Requirement: FR-005-04
When a student requests to join a club, the system shall notify each officer of the club. When an officer or the administrator accepts or rejects the request, the system shall notify the student who asked. (FR-005.2)

## Functional Requirement: FR-005-05
When an officer or the administrator adds a student to a club or removes them from it, the system shall notify that student. When the administrator changes a member's role, the system shall notify that member, and also the previous President if they were moved to Vice President. (FR-005.2)

## Functional Requirement: FR-005-06
Each notification shall have a message, a type, the time it was created, whether it has been read, and, when there is a page to go to, a link to it (for example the club's page). (FR-005.2)

## Functional Requirement: FR-005-07
A signed-in student shall see their own notifications at `/notifications`, newest first, with how many are unread. (FR-005.2)

## Functional Requirement: FR-005-08
A student shall be able to mark one of their notifications as read, which opens its link if it has one, and to mark all of their notifications as read. (FR-005.2)

## Functional Requirement: FR-005-09
Every page shall know how many unread notifications the signed-in student has, so the header can show it. (FR-005.2)

## Non-Functional Requirement: NFR-005-01
A student shall only ever see or change their own notifications. Opening or marking another student's notification shall get "Page not found" (FR-006-04), so the system never reveals that it exists. The recipient always comes from the sign-in (NFR-008-01).

## Non-Functional Requirement: NFR-005-02
Notifications shall be stored in ClubHub's own database and never sent outside it. No mail account, password or mail server is needed.

## Non-Functional Requirement: NFR-005-03
A notification shall keep its message and link even after its club is deleted, so deleting a club never fails because of notifications that mention it.

## Non-Functional Requirement: NFR-005-04
The administrator, who has no student profile, shall be refused the notification pages with HTTP 403 (FR-009-15).

## Non-Functional Requirement: NFR-005-05
An automated test shall cover each scenario below.

## Acceptance Criteria

### FR-005.2 Back End: Email notifications (#67)

#### From the user story (#67)

The issue says "email"; per the decision above, "notified" means an in-app notification.

```gherkin
Feature: Back End: Email notifications

Scenario: Members are notified by email
Given a club has members
When a club president creates an event
Then every member of the club is notified by email
```

#### Extra scenarios

These are not part of the original user story. They were added so that each functional and non-functional requirement above has a scenario to test against.

```gherkin
Scenario: Founder is notified when their club is approved or rejected
Given a student registered a club that is pending
When the administrator approves it, or rejects it with a reason
Then the founder gets a notification saying so, with the reason if it was rejected
And the notification links to the club's page
```

```gherkin
Scenario: Members are notified when their club is deleted
Given a club has members
When the administrator deletes the club
Then every member it had gets a notification that it was deleted
And the club is deleted even though notifications mention it
```

```gherkin
Scenario: Join requests notify officers and the student who asked
Given a club has a President and a Treasurer
When a student requests to join
Then the President and the Treasurer each get a notification
And when an officer accepts or rejects the request, the student who asked is notified
```

```gherkin
Scenario: Membership changes notify the student
Given a student is a Regular Member of a club
When the administrator makes them President
Then they are notified of their new role
And the previous President is notified that they are now Vice President
```

```gherkin
Scenario: Student reads their notifications
Given a student has three notifications, two unread
When they open /notifications
Then they see their three notifications, newest first, and that two are unread
And when they mark one as read, they are taken to its link and one is unread
And when they mark all as read, none are unread
```

```gherkin
Scenario: Students only see their own notifications
Given Priya has a notification
When Butch opens or marks Priya's notification
Then he gets "Page not found"
And Priya's notification is unchanged
```

```gherkin
Scenario: Administrator has no notifications page
Given the administrator is signed in
When they open /notifications
Then the request is refused with HTTP 403
```
