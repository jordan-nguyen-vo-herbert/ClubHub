# Feature Requirements

Roles and club approval (FR-009 User Roles and Permissions, #14), split on the board into FR-009.1 Back End: Roles and club approval (#62) and FR-009.2 Front End: Admin review page (#63). ClubHub gets an administrator who reviews club registrations and moderates clubs, and the two kinds of signed-in user (students and the administrator) each get only the actions that fit them. FR-009.1 is the Java only; FR-009.2 builds the pages from the fixed names in `design.md`. This feature also closes the Sprint 1 scenarios that waited on club approval, from #7, #9, #32 and #33.

## User Story: US-09

**As a** university administrator,  
**I need** to assign students roles that grant the necessary permissions,  
**so that** they can manage their student organizations.

### Details and Assumptions
- University administrators can assign roles to students.
- Officer-level permissions allow students to manage their clubs.
- Officer-level actions include creating events and managing members.

## User Story: US-09.1 (FR-009.1 Back End: Roles and club approval, #62)

**As a** university administrator,  
**I need** to approve clubs and assign students roles that grant the necessary permissions,  
**so that** they can manage their student organizations.

### Details and Assumptions
- Needs FR-010 (sign-in).
- ClubHub has one administrator account, `admin`. Its password comes from a setting: `1234` on a team member's machine, and a different value wherever ClubHub is deployed.
- An administrator is not a student: no WSU ID, no club memberships, no student profile.

## User Story: US-09.2 (FR-009.2 Front End: Admin review page, #63)

**As a** university administrator,  
**I need** a page listing pending clubs with approve and reject controls,  
**so that** I can review requests quickly.

## Functional Requirement: FR-009-01
The system shall have an administrator account with the username `admin`. At every startup it shall create the account if it is missing, and set its password from the setting `clubhub.admin.password`, which defaults to `1234` and is replaced by the environment variable `CLUBHUB_ADMIN_PASSWORD` when that is set. (FR-009.1)

## Functional Requirement: FR-009-02
The administrator shall sign in on the same sign-in page as students, with the username `admin` in the email field. The header shall show "Signed in as Administrator". (FR-009.1)

## Functional Requirement: FR-009-03
The administrator shall see a list of club registrations at `/admin/clubs`, each with its founder's name and email, its details and its status. Pending clubs come first, oldest first, so the longest-waiting request is at the top. The list can be filtered to one status. (FR-009.1)

## Functional Requirement: FR-009-04
The administrator shall be able to approve a pending club. The club's status becomes Approved and it becomes visible to every student. (FR-009.1)

## Functional Requirement: FR-009-05
The administrator shall be able to reject a pending club with a reason of 1 to 500 characters. The club's status becomes Rejected, and the reason is saved for the student who submitted it, who sees it on My Club Requests. A rejection without a reason, or with a longer reason, shall be refused. (FR-009.1)

## Functional Requirement: FR-009-06
Only a pending club shall be approved or rejected. Approving or rejecting a club that was already reviewed shall change nothing, and tell the administrator it was already reviewed. (FR-009.1)

## Functional Requirement: FR-009-07
A pending or rejected club's page shall be shown only to its founder and to the administrator. Any other student who opens it shall get the "Page not found" page (FR-006-04). (FR-009.1)

## Functional Requirement: FR-009-08
Club search shall return approved clubs only. (FR-009.1)

## Functional Requirement: FR-009-09
A student shall only be able to request to join an approved club. (FR-009.1)

## Functional Requirement: FR-009-10
The administrator shall be able to delete a club. Its members, join requests, events and the attendance recorded for those events shall be deleted with it. The students themselves are not deleted. (FR-009.1)

## Functional Requirement: FR-009-11
The administrator shall be able to change a club member's role to President, Vice President, Treasurer, Secretary or Regular Member. A club always has exactly one President: making a member President makes the previous President a Vice President, and the President's role can't be changed to anything else directly. (FR-009.1)

## Functional Requirement: FR-009-12
A student whose role in a club is President, Vice President, Treasurer or Secretary is an officer of that club, and shall be able to do everything an officer can: manage members, accept and reject join requests, create events and record attendance. (FR-009.1)

## Functional Requirement: FR-009-13
The administrator shall be able to do every officer action in every club except create events: manage members, accept and reject join requests, and view and record attendance. An event needs a student as its creator (FR-005.1). (FR-009.1)

## Functional Requirement: FR-009-14
The administrator shall be able to read all feedback from FR-008, newest first, at `/admin/feedback`. (FR-009.1)

## Functional Requirement: FR-009-15
The actions that need a student profile shall refuse the administrator with HTTP 403 instead of failing: registering a club, requesting to join, My Club Requests, My student profile, sending feedback and creating an event. (FR-009.1)

## Functional Requirement: FR-009-16
The admin review page shall list the pending clubs with approve and reject controls, and My Club Requests shall show each request's status, link an approved club to its page, and show a rejected club's reason. (FR-009.2)

## Non-Functional Requirement: NFR-009-01
Every administrator action shall be checked on the server: every URL under `/admin/` shall require the administrator role and refuse anyone else with HTTP 403. Hiding a button is not enough (NFR-004-01).

## Non-Functional Requirement: NFR-009-02
Whether someone may act as an officer of a club (an officer of that club, or the administrator) shall be decided by one check, `ClubPermissions.canManage`, used by every controller that needs it.

## Non-Functional Requirement: NFR-009-03
The administrator's password shall be stored only as a BCrypt hash, never shown in a page or log message. The default `1234` is for team members' machines only; a deployed ClubHub shall set `CLUBHUB_ADMIN_PASSWORD`, because the default is public in the repository.

## Non-Functional Requirement: NFR-009-04
The administrator shall be stored separately from students, so it never appears in a member list, a WSU ID lookup, or as a club's founder or member.

## Non-Functional Requirement: NFR-009-05
An automated test shall cover each FR-009.1 scenario below.

## Acceptance Criteria

### FR-009.1 Back End: Roles and club approval (#62)

#### From the user story (#62)

```gherkin
Feature: Back End: Roles and club approval

Scenario: Administrator approves a pending club
Given a club is pending
When an administrator approves it
Then the club is approved and visible to every student
```

```gherkin
Scenario: Administrator rejects a club with a reason
Given a club is pending
When an administrator rejects it with a reason
Then the club is rejected
And the reason is saved for the submitter
```

```gherkin
Scenario: Pending club hidden from other students
Given a club is pending
When a student who did not submit it opens its page
Then the club is not shown
```

```gherkin
Scenario: Pending clubs excluded
Given a club is pending
When a student searches for clubs
Then the pending club is not in the results
```

```gherkin
Scenario: Student uses assigned officer permissions
Given a student has been assigned officer-level permissions
When the student manages the club
Then the system allows the student to perform officer-level actions
And the student can create events and manage members
```

#### Extra scenarios

These are not part of the original user story. They were added so that each functional and non-functional requirement above has a scenario to test against.

```gherkin
Scenario: Administrator signs in
Given ClubHub has started
When someone signs in with the username "admin" and the administrator password
Then they are signed in as the administrator
And the header shows "Administrator"
```

```gherkin
Scenario: Students can't use administrator pages
Given a signed-in student
When they open or post to any URL under /admin/
Then the request is refused with HTTP 403
And nothing changes
```

```gherkin
Scenario: Rejection needs a reason
Given a club is pending
When an administrator rejects it without a reason
Then the club stays pending
And the administrator is told to enter a reason
```

```gherkin
Scenario: A reviewed club can't be reviewed again
Given a club was already approved
When an administrator approves or rejects it
Then its status doesn't change
And the administrator is told it was already reviewed
```

```gherkin
Scenario: Administrator deletes a club
Given a club has members, a join request and an event with attendance
When an administrator deletes the club
Then the club, its members, its join request, its event and the attendance are gone
And its students still have their profiles
```

```gherkin
Scenario: A club always has one President
Given a club's President is Butch and Priya is a Regular Member
When an administrator makes Priya President
Then Priya is President and Butch is Vice President
And when the administrator tries to make Priya a Regular Member, it is refused
```

```gherkin
Scenario: Administrator manages any club's members
Given the administrator is signed in
When they add, remove or accept a member in any club
Then the change is made as if they were an officer of that club
```

```gherkin
Scenario: Administrator can't use student-only actions
Given the administrator is signed in
When they try to register a club, request to join, open My Club Requests, open My student profile, send feedback or create an event
Then each request is refused with HTTP 403 instead of failing
```

### FR-009.2 Front End: Admin review page (#63)

```gherkin
Feature: Front End: Admin review page

Scenario: Administrator sees pending clubs
Given there are pending clubs
When an administrator opens the review page
Then each pending club is listed with approve and reject buttons
```

```gherkin
Scenario: Viewing request status
Given a student has submitted a club
When they open My Club Requests
Then they see whether it is pending, approved or rejected
```

```gherkin
Scenario: Approved request links to club page
Given a student's club was approved
When they open My Club Requests
Then the request links to the club's page
```

```gherkin
Scenario: Rejected request shows reason
Given a student's club was rejected
When they open My Club Requests
Then they see the administrator's reason
```

```gherkin
Scenario: Successful club registration
Given a student submits a valid club registration
Then the confirmation says an administrator will review the request
```
