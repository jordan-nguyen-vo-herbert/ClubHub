# Feature Design

## Related Requirements
FR-011-01 to FR-011-09, NFR-011-01 to NFR-011-05 (see `requirements.md`)

## UML Diagrams

The diagrams are written in Mermaid, which GitHub draws directly in this file.

### Sequence: a student opens My Clubs

```mermaid
sequenceDiagram
    actor Student
    participant MC as MyClubsController
    participant Members as MemberRepository
    participant Events as EventRepository

    Student->>MC: GET /my-clubs
    MC->>Members: findByStudent(signed-in student)
    Members-->>MC: every membership they have
    MC->>MC: keep approved clubs, sort by club name
    loop each club
        MC->>Members: countMembersByClub(clubID)
        MC->>Events: findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(club, today in Pullman)
    end
    MC-->>Student: myClubsDashboard.html with ${clubs}
```

### Sequence: a member leaves a club

```mermaid
sequenceDiagram
    actor Student
    participant MC as MyClubsController
    participant Members as MemberRepository

    Student->>MC: POST /clubs/{clubID}/leave
    MC->>Members: findByStudentAndClub(signed-in student, club)
    alt Not a member of this club
        MC-->>Student: HTTP 404
    else The President
        MC-->>Student: Redirect to /my-clubs with an error
    else Any other member
        MC->>MC: club.removeMember(membership)
        MC->>Members: delete(membership)
        MC-->>Student: Redirect to /my-clubs with "You left {club}."
    end
```

### Sequence: the President hands over the presidency

```mermaid
sequenceDiagram
    actor President
    participant MC as MyClubsController
    participant Members as MemberRepository
    participant Students as StudentRepository
    participant MS as MembershipService
    participant NS as NotificationService

    President->>MC: POST /clubs/{clubID}/transfer (studentNumber)
    MC->>Members: findByStudentAndClub(signed-in student, club)
    alt Not this club's President
        MC-->>President: HTTP 403
    else The President
        MC->>Students: findByStudentNumber(trimmed WSU ID)
        alt Blank, no such student, not a member, or their own WSU ID
            MC-->>President: Redirect to /my-clubs with transferError on that tile
        else Another member
            MC->>MS: makePresident(club, the member's membership)
            MS->>Members: save(previous President as Vice President)
            MS->>Members: save(new President)
            MS->>NS: roleChanged(club, member), once for each
            MC-->>President: Redirect to /my-clubs with a success message
        end
    end
```

### Class diagram: new and changed classes

```mermaid
classDiagram
    class MyClubsController {
        +myClubs(ClubHubPrincipal, Model) String
        +leave(Long, ClubHubPrincipal, RedirectAttributes) String
        +transfer(Long, String, ClubHubPrincipal, RedirectAttributes) String
    }
    class MyClubResponse {
        <<record>>
        +Long clubID
        +String clubName
        +String area
        +String description
        +long memberCount
        +String roleLabel
        +boolean officer
        +boolean president
        +List~EventResponse~ upcomingEvents
        +from(Member, long, List~EventResponse~)$ MyClubResponse
    }
    class MembershipService {
        +makePresident(Club, Member) void
    }
    class MemberRepository {
        <<interface>>
        +findByStudent(Student) List
        +findByStudentAndClub(Student, Club) Optional
        +countMembersByClub(Long) long
    }
    class EventRepository {
        <<interface>>
        +findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(Club, LocalDate) List
    }
    class Club {
        +addMember(Student, ClubRole) void
        +removeMember(Member) void
    }
    class EventResponse {
        <<record>>
    }
    class NotificationService {
        +roleChanged(Club, Member) void
    }
    class AdminController
    class SecurityConfig

    MyClubsController --> MemberRepository
    MyClubsController --> EventRepository
    MyClubsController --> MembershipService
    MyClubsController ..> MyClubResponse : builds
    MyClubResponse --> EventResponse
    MembershipService --> MemberRepository
    MembershipService --> NotificationService
    AdminController --> MembershipService
```

## Design Notes

- **Main classes or components:**
  - `MyClubsController` (new, `controller`): the My Clubs page, leaving and handing over the presidency.
  - `MyClubResponse` (new, `dto`): one tile. `from(member, memberCount, upcomingEvents)` builds it, including the role label.
  - `MembershipService` (new, `service`): `makePresident(club, member)`, the one place the President rule (FR-009-11) is applied. Both the handover and the administrator's role change call it (NFR-011-03).
  - `MemberRepository` (changed): `findByStudent(Student)`.
  - `EventRepository` (changed): `findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(Club, LocalDate)`, the next three events from a date on.
  - `Club` (changed): `removeMember(Member)`, which takes a membership off the club's member list.
  - `AdminController` (changed): `changeRole` calls `MembershipService.makePresident` when the new role is President, instead of its own loop.
  - `SecurityConfig` (changed): the new URLs are for students only.
  - `EventResponse` and `NotificationService.roleChanged` are reused unchanged.
- **Responsibilities:**
  - `myClubs` reads the student's memberships, keeps those whose club is approved, and sorts them by club name, ignoring case. For each club it counts the members (`countMembersByClub`, from FR-007.1) and reads the next three events from today. "Today" is `LocalDate.now(ZoneId.of("America/Los_Angeles"))`, because the deployed server's clock may run on UTC, where the date changes at 4 p.m. in Pullman.
  - The role label is "Member" for `REGULARMEMBER`, and "Officer: " plus `ClubRole.getRole()` for the other roles, using `ClubRole.isOfficer()`. A President's tile says "Officer: President".
  - `leave` and `transfer` look up the acting member with `findByStudentAndClub`, using the student from the sign-in and the club from the URL (NFR-011-02). Nothing in a form or URL names whose membership changes, except the WSU ID of the new President.
  - `leave` both takes the membership off the club's list (`club.removeMember`) and deletes it. `Club.members` cascades every operation (`CascadeType.ALL`), so if the list is loaded when the change is saved, Hibernate would save a membership that is only deleted again. Removing it from the list too makes the delete stick, whether the list is loaded or not.
  - `transfer` checks, in this order: the club exists (404), the acting student is its President (403, NFR-011-01), then the WSU ID (FR-011-09). Only then does it call `MembershipService.makePresident`.
  - `makePresident(club, member)` makes every other President of the club a Vice President, then makes `member` President, saves each change, and calls `NotificationService.roleChanged` for each member whose role changed. If `member` is already President, it changes nothing and sends nothing. It is the code that is in `AdminController.changeRole` today, moved so both callers share it.
  - Leaving sends no notification (FR-011-06): no one removed the student, so "You were removed from {club}" would be wrong.
- **Messages:**

  | When | Flash attribute | Message |
  |---|---|---|
  | A member leaves | `success` | "You left {club}." |
  | The President tries to leave | `error` | "Make another member President before you leave {club}." |
  | The presidency is handed over | `success` | "{first name} {last name} is now President of {club}. You are now Vice President." |
  | Blank WSU ID | `transferError` | "Please enter a WSU ID." |
  | No student has that WSU ID | `transferError` | "No student found with that WSU ID." |
  | The student is not a member | `transferError` | "This student is not a member of {club}." |
  | The President's own WSU ID | `transferError` | "You are already the President of {club}." |

  The first two `transferError` messages match the add-member form's wording (FR-004-02).
- **Important interactions (fixed names for front-end and test work):**

  | What | Name or URL |
  |---|---|
  | My Clubs page | `GET /my-clubs`, template `myClubsDashboard.html`, title "My Clubs - ClubHub". `myClubs.html` is already My Club Requests |
  | Tiles on the page | `${clubs}`, a list of `MyClubResponse`: `clubID`, `clubName`, `area` (the area's display name), `description`, `memberCount`, `roleLabel`, `officer`, `president`, `upcomingEvents` (a list of `EventResponse`: `title`, `eventDate`, `eventTime`, `location`, at most three) |
  | Fixed page text | No tiles: "You are not in any clubs yet." with a link to `/clubs/search`. No events on a tile: "No upcoming events." Member count: "{n} members", or "1 member" |
  | Leave a club | `POST /clubs/{clubID}/leave`, button "Leave club" on every tile except the President's, with `onsubmit="return confirm(...)"` like the administrator's Delete button; then redirect to `/my-clubs` |
  | Hand over the presidency | `POST /clubs/{clubID}/transfer`, field `studentNumber` (the new President's WSU ID), button "Make President", on the President's tile only, with a confirm like Leave; then redirect to `/my-clubs` |
  | Manage members | a link to `/clubs/{clubID}/members` (FR-004.2) on officers' tiles |
  | Messages on the page | `${success}` and `${error}` at the top of the page; a refused handover also sets `${transferError}`, `${transferClubID}` (the tile it belongs to) and `${studentNumber}` (what was typed), like the add-member form (FR-004.2) |
  | Header link | "My Clubs" `/my-clubs` for `hasRole('STUDENT')`, just before "My Club Requests", in `fragments/nav.html` and on the home page (`index.html`) |
  | Who can use them | `hasRole('STUDENT')`; the administrator gets 403 |

- **HTTP status of refusals:**

  | Situation | Result |
  |---|---|
  | The club doesn't exist | 404, "Page not found" (FR-006-04) |
  | Leaving a club you are not a member of | 404 |
  | Handing over a presidency you don't hold | 403 |
  | The administrator, on any of the three URLs | 403 (`SecurityConfig`) |
  | A signed-out visitor | Redirect to `/login` (FR-010-05) |

- **Assumptions:**
  - A WSU ID is valid when a student has it and that student is a member of the club. ClubHub doesn't check the WSU ID's format anywhere, so a badly formed ID is simply "No student found with that WSU ID."
  - An event "today" is still listed after its time has passed; tiles compare dates only.
  - A President who is the club's only member can't hand over or leave. The administrator can delete the club (FR-009-10).
  - No database change: the feature only reads and changes the existing `member` table.
  - `ClubController.removeMember` (FR-004-03) deletes a membership without taking it off the club's list. It works in the app because that request never loads the list, but a `@Transactional` test only sees the removal after `entityManager.flush()` and `clear()` (see `NonOfficerRefusedTest`). It can use `club.removeMember` later; that's not part of this feature.
- **Not in this feature:** notifying officers when a member leaves, handing over other officer roles, changing `Club.founder`, events on the club page or a calendar (FR-005.3, #68), and attendance or analytics on the tiles (FR-007).
