# Implementation Plan

## Tasks

### FR-009.1 Back End: Roles and club approval (#62, Yohann)
- [x] `Administrator` and `AdministratorRepository`: username (unique, lowercase) and BCrypt password hash
- [x] `application.yaml`: `clubhub.admin.username` (`admin`) and `clubhub.admin.password` (`${CLUBHUB_ADMIN_PASSWORD:1234}`)
- [x] `AdminAccountSetup`: at every startup, create the administrator if missing, or update its hash if the password setting changed
- [x] `ClubHubPrincipal` (an abstract class), `AdminPrincipal` (`ROLE_ADMIN`, first name "Administrator") and `StudentPrincipal` extending it
- [x] `AccountUserDetailsService`: the administrator by username, otherwise the student by email; delete `StudentUserDetailsService`
- [x] `SecurityConfig`: `/admin/**` for `ADMIN`; the student-only actions in FR-009-15 for `STUDENT`
- [x] `ClubPermissions`: `canManage` and `requireManager` for officers and the administrator, and `studentOf` for the signed-in student
- [x] `ClubController`: take `ClubHubPrincipal`, use `ClubPermissions` instead of `isClubOfficer`, hide unapproved clubs from other students, only allow join requests for approved clubs, and add `isAdmin` and `roleOptions` to the club and member pages
- [x] `EventController`: take `ClubHubPrincipal` and use `ClubPermissions` instead of its own officer checks, so the administrator can view and record attendance
- [x] `Club`: `rejectionReason`, `reviewedAt`, `reject(reason)`, and `approve()` records the review time; `ClubResponse` gets `rejectionReason`
- [x] `Member`: `changeRole(role)`
- [x] `ClubRepository.searchClubs`: approved clubs only
- [x] Repositories for deleting a club: events by club, attendance by event, join requests by club
- [x] `AdminController`: the review list, approve, reject, delete, change role and the feedback list, with the messages in `design.md`
- [x] `ClubReviewResponse` and `FeedbackResponse`
- [x] Tests: `@WithMockAdmin`, a test-only stand-in for the two admin templates FR-009.2 adds, one test per FR-009.1 scenario, and approve the clubs in the existing search and navigation tests, which now only find approved clubs
- [x] Check by hand against the local PostgreSQL: sign in as `admin`, approve, reject, delete, change a role, and every student-only action as the administrator

### FR-009.2 Front End: Admin review page (#63, Daniel)
- [x] `admin/clubs.html` and `admin/feedback.html`, from the fixed names in `design.md`
- [x] `fragments/nav.html`: "Review clubs" and "Feedback inbox" for `hasRole('ADMIN')`; "Register a club", "My student profile" and "My Club Requests" for `hasRole('STUDENT')`
- [x] `login.html`: `type="text"` for the email field, so `admin` can be typed
- [x] `clubMembers.html`: the role control for the administrator
- [x] `myClubs.html`: the status, a link for approved clubs and the reason for rejected clubs
- [x] `club.html`: the confirmation says an administrator will review the request
- [x] Template tests (`RoleTests/AdminPagesTest`) and browser tests (`SeleniumTests/Sprint3SeleniumTest`)

### Tests
- [ ] `validation.md` for this folder (TBD)
- [ ] Automated tests from `validation.md` (TBD)

## Files to Create or Modify

All paths are under `code/backend/`.

- `src/main/java/com/clubhub/entities/Administrator.java` (new): the administrator account
- `src/main/java/com/clubhub/repository/AdministratorRepository.java` (new): find by username
- `src/main/java/com/clubhub/security/ClubHubPrincipal.java` (new): what every signed-in user has
- `src/main/java/com/clubhub/security/AdminPrincipal.java` (new): the signed-in administrator
- `src/main/java/com/clubhub/security/AccountUserDetailsService.java` (new, replaces `StudentUserDetailsService.java`): sign-in lookup for both
- `src/main/java/com/clubhub/security/AdminAccountSetup.java` (new): creates or updates the administrator at startup
- `src/main/java/com/clubhub/security/ClubPermissions.java` (new): the officer-or-administrator check
- `src/main/java/com/clubhub/security/StudentPrincipal.java`, `SecurityConfig.java`: the roles
- `src/main/java/com/clubhub/controller/AdminController.java` (new): the administrator's actions
- `src/main/java/com/clubhub/controller/ClubController.java`, `EventController.java`: the shared check and club visibility
- `src/main/java/com/clubhub/dto/ClubReviewResponse.java`, `FeedbackResponse.java` (new), `ClubResponse.java`: what the pages show
- `src/main/java/com/clubhub/entities/Club.java`, `Member.java`: review and role changes
- `src/main/java/com/clubhub/repository/ClubRepository.java`, `EventRepository.java`, `AttendanceRepository.java`, `MembershipRequestRepository.java`: approved-only search and deleting a club
- `src/main/resources/application.yaml`: the administrator settings
- `src/test/java/com/clubhub/support/WithMockAdmin.java` (new), and `AdminTemplateStubs.java` (new, deleted once FR-009.2 added the real admin templates): test helpers
- `src/test/java/com/clubhub/RoleTests/` (new): the FR-009.1 tests
- `src/test/java/com/clubhub/ClubTests/` and `NavigationTests/`: approve the clubs the search tests look for

## Dependencies

- **Libraries:** none new.
- **Features:**
  - FR-010 User Authentication (#5): sign-in, BCrypt and the header the administrator appears in.
  - FR-002 Club Registration, FR-003 Club Search, FR-004 Manage Members and FR-005.1 Events (#66): the clubs, search, member and event actions whose permissions change.
  - FR-008 Feedback (#11): the feedback the administrator reads.
- **Work that depends on this feature:**
  - FR-009.2 Front End: Admin review page (#63) and the front-end changes listed in `design.md`.
  - FR-005.2 Email notifications (#67) can use `ClubPermissions` to find who may create events.
