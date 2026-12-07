# Implementation Plan

## Tasks

### FR-011.1 Back End: My Clubs, leaving and presidency transfer (#TBD, Jordan)
- [x] `MemberRepository`: `findByStudent(Student)`
- [x] `EventRepository`: `findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(Club, LocalDate)`
- [x] `Club`: `removeMember(Member)`, which takes a membership off the club's member list
- [x] `MyClubResponse` (new, `dto`): the tile fields in `design.md`, with `from(member, memberCount, upcomingEvents)` building the role label
- [x] `MembershipService` (new, `service`): `makePresident(club, member)`, the President rule from `AdminController.changeRole`, with its role-change notifications (FR-005-05)
- [ ] `AdminController.changeRole`: call `MembershipService.makePresident` when the new role is President. This is Yohann's code (FR-009.1, #62), so tell him first; `AdminModerationTest` and `NotificationTriggersTest` must still pass unchanged
- [x] `MyClubsController` (new, `controller`): `GET /my-clubs` (FR-011-01 to FR-011-04), `POST /clubs/{clubID}/leave` (FR-011-06, FR-011-07) and `POST /clubs/{clubID}/transfer` (FR-011-08, FR-011-09, NFR-011-01), with the messages and status codes in `design.md`
- [x] `SecurityConfig`: add `/my-clubs`, `/clubs/*/leave` and `/clubs/*/transfer` to `STUDENT_ONLY_PAGES` (NFR-011-04)
- [x] Tests: one class per back-end scenario in `requirements.md` (TC-011-01 to TC-011-09 in `validation.md`)
- [ ] Check by hand against the local PostgreSQL: open My Clubs as a member and as an officer, leave a club, try to leave as President, and hand over the presidency

### FR-011.2 Front End: My Clubs page (#TBD, Jordan)
- [x] `myClubsDashboard.html` (new): the header (FR-006-07), the `success` and `error` messages, one tile per club with its name linking to the club page, area, description, member count, role label and up to three events, the empty states, and the actions that fit the role (FR-011-05)
- [x] The "Make President" form on the President's tile: the WSU ID field named `studentNumber`, and `transferError` with the typed WSU ID when `transferClubID` is that tile's club
- [x] "Leave club" and "Make President" ask to confirm first, with `onsubmit="return confirm(...)"` as on the administrator's Delete button
- [x] Every form uses `th:action`, so the CSRF token is included (FR-010)
- [x] `fragments/nav.html` and `index.html`: a "My Clubs" link for `hasRole('STUDENT')`, before "My Club Requests"
- [x] `styles.css`: the tiles, the role label and the event list
- [x] Rendered-page tests for TC-011-10 and TC-011-11, written like `NotificationPageTest`
- [ ] Check by hand in a browser: each button and message, a long club description, and a club with three events

### Coordination
- [x] `mission.md`: FR-011 added to In Scope, and the brainstorm's "officer transitions" limited to what this feature doesn't do
- [x] `roadmap.md`: FR-011 added to Phase 3, with a completion criterion
- [x] `navigation/requirements.md` and `navigation/design.md`: "My Clubs" added to the signed-in links
- [ ] Yohann (FR-009.1, #62): agree before `AdminController.changeRole` moves its President rule into `MembershipService`
- [ ] FR-005.3 (#68, Daniel): once officers can create events, check that they appear on the tiles; no change is needed here
- [ ] Board: issues for FR-011, FR-011.1, FR-011.2, this spec (SDD) and its tests (TEST), then replace each #TBD

### Tests
- [x] `validation.md` for this folder
- [x] Automated tests from `validation.md`: TC-011-01 to TC-011-11

## Files to Create or Modify

All paths are under `code/backend/`.

- `src/main/java/com/clubhub/controller/MyClubsController.java` (new): My Clubs, leave and hand over
- `src/main/java/com/clubhub/dto/MyClubResponse.java` (new): one tile
- `src/main/java/com/clubhub/service/MembershipService.java` (new): the President rule
- `src/main/java/com/clubhub/repository/MemberRepository.java` (changed): `findByStudent`
- `src/main/java/com/clubhub/repository/EventRepository.java` (changed): the next three events
- `src/main/java/com/clubhub/entities/Club.java` (changed): `removeMember`
- `src/main/java/com/clubhub/controller/AdminController.java` (changed): `changeRole` uses `MembershipService`
- `src/main/java/com/clubhub/security/SecurityConfig.java` (changed): the new URLs for students only
- `src/main/resources/templates/myClubsDashboard.html` (new): the My Clubs page
- `src/main/resources/templates/fragments/nav.html` and `index.html` (changed): the "My Clubs" link
- `src/main/resources/static/styles.css` (changed): tile styles
- `src/test/java/com/clubhub/MyClubsTests/` (new): the tests, one class per scenario

## Dependencies

- **Libraries:** none new.
- **Features:**
  - FR-004 Manage Members (#12): memberships, the member management page and Request to Join.
  - FR-005.1 Events (#66): the stored events the tiles list. FR-005.2 notifications (#67): `roleChanged`.
  - FR-007.1 Analytics (#69): `MemberRepository.countMembersByClub`.
  - FR-009.1 Roles and club approval (#62): approved clubs, the President rule and `AdminController.changeRole`.
  - FR-010 User Authentication (#5): the signed-in student.
- **Work that depends on this feature:** none yet. FR-005.3 (#68) makes the event lists fill in.
