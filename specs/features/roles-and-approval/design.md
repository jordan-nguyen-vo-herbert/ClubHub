# Feature Design

## Related Requirements
FR-009-01 to FR-009-16, NFR-009-01 to NFR-009-05 (see `requirements.md`)

## UML Diagrams

The diagrams are written in Mermaid, which GitHub draws directly in this file.

### Sequence: signing in as a student or the administrator

```mermaid
sequenceDiagram
    actor User
    participant Security as Spring Security filter chain
    participant Accounts as AccountUserDetailsService
    participant Admins as AdministratorRepository
    participant Students as StudentRepository

    User->>Security: POST /login (email field, password)
    Security->>Accounts: loadUserByUsername(typed value)
    Accounts->>Admins: findByUsername(typed value in lowercase)
    alt The administrator's username
        Admins-->>Accounts: Administrator
        Accounts-->>Security: AdminPrincipal (ROLE_ADMIN, first name "Administrator")
    else Anything else
        Accounts->>Students: findByEmail(typed value in lowercase)
        Students-->>Accounts: Student, or nothing
        Accounts-->>Security: StudentPrincipal (ROLE_STUDENT), or "not found"
    end
    Security-->>User: Signed in, or /login?error with the same message either way
```

### Sequence: approving or rejecting a club

```mermaid
sequenceDiagram
    actor Admin
    participant Security as Spring Security filter chain
    participant AC as AdminController
    participant Clubs as ClubRepository

    Admin->>Security: POST /admin/clubs/{clubID}/reject (reason, CSRF token)
    alt Not the administrator
        Security-->>Admin: HTTP 403
    else The administrator
        Security->>AC: rejectClub(clubID, reason)
        AC->>Clubs: findById(clubID)
        alt Not pending, or reason blank or over 500 characters
            AC-->>Admin: Redirect to /admin/clubs with the error
        else Pending, valid reason
            AC->>Clubs: save(club after club.reject(reason))
            AC-->>Admin: Redirect to /admin/clubs with "Rejected Chess Club."
        end
    end
```

Approving is the same without a reason, and calls `club.approve()`.

### Sequence: one permission check for officers and the administrator

```mermaid
sequenceDiagram
    actor User
    participant Controller as ClubController or EventController
    participant Perm as ClubPermissions
    participant Members as MemberRepository

    User->>Controller: Officer action, e.g. POST /clubs/{clubID}/members
    Controller->>Perm: requireManager(club, principal)
    alt The administrator
        Perm-->>Controller: Allowed
    else A student
        Perm->>Members: findByStudentAndClub(student, club)
        alt Member with an officer role
            Perm-->>Controller: Allowed
        else Regular Member or not a member
            Perm-->>User: HTTP 403
        end
    end
```

### Class diagram: new and changed classes

```mermaid
classDiagram
    class ClubHubPrincipal {
        <<abstract>>
        +getFirstName() String
        +getStudentId() Long
        +isAdmin() boolean
    }
    class StudentPrincipal
    class AdminPrincipal
    class AccountUserDetailsService {
        +loadUserByUsername(String) UserDetails
    }
    class AdminAccountSetup {
        +run(ApplicationArguments) void
    }
    class ClubPermissions {
        +canManage(Club, ClubHubPrincipal) boolean
        +requireManager(Club, ClubHubPrincipal) void
        +studentOf(ClubHubPrincipal) Optional
    }
    class Administrator {
        -Long id
        -String username
        -String password
    }
    class Club {
        -ClubStatus status
        -String rejectionReason
        -Instant reviewedAt
        +approve() void
        +reject(String) void
    }
    class Member {
        +changeRole(ClubRole) void
    }
    class AdminController {
        +clubList(ClubStatus, Model) String
        +approveClub(Long) String
        +rejectClub(Long, String) String
        +deleteClub(Long) String
        +changeRole(Long, Long, String) String
        +feedbackList(Model) String
    }
    class ClubController
    class EventController

    ClubHubPrincipal <|-- StudentPrincipal
    ClubHubPrincipal <|-- AdminPrincipal
    AccountUserDetailsService ..> StudentPrincipal : creates
    AccountUserDetailsService ..> AdminPrincipal : creates
    AdminPrincipal --> Administrator : wraps
    AdminAccountSetup ..> Administrator : creates or updates
    ClubController --> ClubPermissions
    EventController --> ClubPermissions
    AdminController --> Club
    AdminController --> Member
```

## Design Notes

- **Main classes or components:**
  - `Administrator` and `AdministratorRepository` (new): the administrator account, stored apart from students (NFR-009-04).
  - `AdminAccountSetup` (new, `security`): runs at every startup, like `PasswordMigration`, and creates or updates the administrator from the settings (FR-009-01).
  - `ClubHubPrincipal` (new, `security`): what every signed-in user has, a first name for the header, an optional student ID and whether they are the administrator. `StudentPrincipal` (changed) and `AdminPrincipal` (new) extend it. It is an abstract class, not an interface, because Spring Data fills interface-typed controller parameters with an empty stand-in before Spring Security can put the signed-in user there.
  - `AccountUserDetailsService` (replaces `StudentUserDetailsService`): finds the administrator by username, otherwise a student by email.
  - `ClubPermissions` (new, `security`): the one officer-or-administrator check (NFR-009-02), replacing `ClubController.isClubOfficer` and the three copies in `EventController`.
  - `AdminController` (new): the review list, approve, reject, delete, change role and the feedback list.
  - `ClubReviewResponse` and `FeedbackResponse` (new, `dto`): what the admin pages show.
  - `Club`, `Member`, `ClubResponse`, `ClubRepository`, `MembershipRequestRepository`, `EventRepository`, `AttendanceRepository`, `ClubController`, `EventController` and `SecurityConfig` (changed).
- **Responsibilities:**
  - `SecurityConfig` refuses non-administrators for `/admin/**` (NFR-009-01), and refuses the administrator for the student-only actions in FR-009-15. Everything else stays "any signed-in user".
  - Controllers take `@AuthenticationPrincipal ClubHubPrincipal` instead of `StudentPrincipal`, so a signed-in administrator is never mistaken for a signed-out visitor and sent back to `/login`.
  - `Club.approve()` and `Club.reject(reason)` record the review time. `AdminController` only calls them for a pending club (FR-009-06).
  - Deleting a club deletes, in order, the attendance on its events, its events, its join requests, then the club (its members go with it through the existing cascade), all in one transaction (FR-009-10).
  - `ClubController.clubPage` returns 404 for a club that isn't approved unless the viewer is its founder or the administrator (FR-009-07). `searchClubs` only returns approved clubs (FR-009-08).
- **Important interactions (fixed names for FR-009.2 and test work):**

  | What | Name or URL |
  |---|---|
  | Review page | `GET /admin/clubs`, template `admin/clubs.html`, title "Review Clubs - ClubHub" |
  | Status filter | Optional `?status=PENDING`, `APPROVED` or `REJECTED`; model `${selectedStatus}` (null for all) and `${statusOptions}` |
  | Clubs on the review page | `${clubs}`, a list of `ClubReviewResponse`: `clubID`, `clubName`, `areaOfInterest`, `description`, `meetingInfo`, `facultyAdvisor`, `contactEmail`, `submittedAt`, `status`, `rejectionReason`, `reviewedAt`, `founderName`, `founderEmail`, `memberCount` |
  | Approve | `POST /admin/clubs/{clubID}/approve`, button "Approve" |
  | Reject | `POST /admin/clubs/{clubID}/reject` with field `reason` (1 to 500 characters), button "Reject" |
  | Delete a club | `POST /admin/clubs/{clubID}/delete`, button "Delete" |
  | After approve, reject or delete | Redirect to `/admin/clubs` with one of `${success}` or `${error}`. A refused rejection also sends `${rejectClubID}` and the typed `${reason}`, so the page can show the error next to that club's reason field |
  | Messages | "Approved {club}.", "Rejected {club}.", "Deleted {club}.", "{club} was already reviewed.", "Enter a reason for rejecting this club.", "Keep the reason to 500 characters or fewer." |
  | Change a member's role | `POST /admin/clubs/{clubID}/members/{memberID}/role` with field `role` (`PRESIDENT`, `VICEPRESIDENT`, `TREASURER`, `SECRETARY` or `REGULARMEMBER`), then redirect to `/clubs/{clubID}/members` with `${success}` or `${error}` |
  | Role messages | "{name} is now {role}.", "A club needs a President. Make another member President first.", "Choose a role from the list." |
  | Member page extras | `/clubs/{clubID}/members` also gets `${isAdmin}` and `${roleOptions}`, so the page can show a role control to the administrator only |
  | Club page extras | `/clubs/{clubID}` also gets `${isAdmin}`. For the administrator `${isOfficer}` is true and `${isMember}` is true, so the existing page shows "Manage members" and hides "Request to Join" with no template change |
  | My Club Requests | Each `ClubResponse` now has `rejectionReason` (null unless rejected) |
  | Feedback for the administrator | `GET /admin/feedback`, template `admin/feedback.html`; `${feedback}`, a list of `FeedbackResponse`: `id`, `category`, `message`, `senderName`, `senderEmail`, `submittedAt`, newest first |
  | Signed in as the administrator | `sec:authorize="hasRole('ADMIN')"`; students are `hasRole('STUDENT')`; the header's `principal.firstName` is "Administrator" |

- **Front-end changes this feature needs (FR-009.2, not in FR-009.1):**
  - `templates/admin/clubs.html` and `templates/admin/feedback.html` (new). Until they exist, those two pages give a server error; every action behind them already works.
  - `fragments/nav.html`: an "Admin" link (`/admin/clubs`) for `hasRole('ADMIN')`, and "Register a club", "My student profile" and "My Club Requests" only for `hasRole('STUDENT')`, because the administrator is refused there (FR-009-15).
  - `login.html`: the email field is `type="email"`, so the browser itself refuses `admin`. Change it to `type="text"` (the server still checks students' emails), or the administrator can't sign in from a browser.
  - `clubMembers.html`: a role control per member for the administrator.
  - `myClubs.html`: show `rejectionReason` for a rejected club, and link approved clubs to their page.
  - `club.html`: the registration confirmation says an administrator will review the request (#63).
- **Assumptions:**
  - The administrator account is the only one. Settings `clubhub.admin.username` (default `admin`) and `clubhub.admin.password` (default `1234`) are in `application.yaml`; Spring reads `CLUBHUB_ADMIN_PASSWORD` instead of the default when it is set, for example on Railway.
  - `AdminAccountSetup` compares the stored hash with the setting at every startup, so changing the setting changes the password at the next start, and a deleted administrator comes back.
  - Database: the `administrator` table and the new `club` columns (`rejection_reason`, `reviewed_at`) are added by `ddl-auto: update` on local PostgreSQL, by `create-drop` on H2 in the tests, and need `SPRING_JPA_HIBERNATE_DDL_AUTO=update` on a deployed database, like the rest of ClubHub. Clubs already stored as Pending stay Pending until reviewed.
  - Clubs registered before this feature are Pending, so they disappear from search until the administrator approves them.
  - Not in this feature: more than one administrator, editing or banning student accounts, editing club details, and email to the founder about the decision.
