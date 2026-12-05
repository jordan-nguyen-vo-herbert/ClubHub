# Feature Validation

My Clubs (FR-011, #TBD). There is one test case for each Gherkin scenario in `requirements.md`: TC-011-01 to TC-011-09 from FR-011.1 Back End: My Clubs, leaving and presidency transfer (#TBD), and TC-011-10 and TC-011-11 from FR-011.2 Front End: My Clubs page (#TBD). The automated tests for these cases are TEST-TBD (#TBD).

Test cases are numbered TC-011-xx, after the feature's requirement IDs (FR-011-xx), so they don't clash with the test cases of other features. The URLs, buttons and messages are the fixed names in `design.md`.

**Test data.** The students come from `SampleStudents` in `code/backend/src/test/java/com/clubhub/StudentTests/`:

- Butch Cougar (WSU ID 011111111), Priya Patel (WSU ID 022222222), Alex Rivera (WSU ID 033333333) and Sam Lee (WSU ID 044444444) have student profiles.
- Chess Club is approved. Butch is its President and Priya its Treasurer, unless a case says otherwise.
- Hiking Club is approved. Sam is its President and Priya a Regular Member.
- Robotics Club was registered by Priya and is still pending, so Priya is its President.
- No student has the WSU ID 099999999.

`{chessClubId}` and `{hikingClubId}` are the clubs' IDs. Dates are counted from the day the test runs, in Pullman's time zone. Every action is done by the signed-in student (NFR-011-02).

**Status.** A case is Not run until its automated test passes on `main`. After that it is Pass or Fail.

## Test Case: TC-011-01 Student sees their clubs and their role in each
**Related Requirement:** FR-011-01, FR-011-02, FR-011-03 (FR-011.1)  
**Preconditions:** Priya is signed in. The clubs are as in the test data.

**Steps:**
1. Open `/my-clubs`.

**Expected Result:** There are two tiles, Chess Club and then Hiking Club. Each shows the club's name linking to its club page, its area of interest, its description and "2 members". Chess Club's role line says "Officer: Treasurer" and Hiking Club's says "Member". There is no tile for Robotics Club.  
**Status:** Not run

## Test Case: TC-011-02 Student who is in no clubs
**Related Requirement:** FR-011-01 (FR-011.1)  
**Preconditions:** Alex is signed in and is not a member of any club.

**Steps:**
1. Open `/my-clubs`.

**Expected Result:** The page opens with no tiles. It says "You are not in any clubs yet." and links to `/clubs/search`.  
**Status:** Not run

## Test Case: TC-011-03 Tile shows the next three upcoming events
**Related Requirement:** FR-011-04 (FR-011.1)  
**Preconditions:** Priya is signed in. Chess Club has five events: "Old Meeting" yesterday, "Game Night" today at 6:00 PM, "Tournament" in 2 days, "Workshop" in 5 days and "Social" in 9 days, each in CUE 203. Hiking Club has no events.

**Steps:**
1. Open `/my-clubs`.

**Expected Result:** Chess Club's tile lists Game Night, Tournament and Workshop, in that order, each with its title, date, time and location. It doesn't list Old Meeting or Social. Hiking Club's tile says "No upcoming events."  
**Status:** Not run

## Test Case: TC-011-04 Member leaves a club
**Related Requirement:** FR-011-06, NFR-011-02 (FR-011.1)  
**Preconditions:** Priya is signed in and is a Regular Member of Hiking Club.

**Steps:**
1. Open `/my-clubs`.
2. On Hiking Club's tile, click "Leave club" and confirm.
3. Open `/clubs/{hikingClubId}` and click "Request to Join".

**Expected Result:** Step 2 redirects to `/my-clubs`, which says "You left Hiking Club." and has no Hiking Club tile. Priya is no longer in Hiking Club's member list, and no notification was created. In step 3 the request is submitted.  
**Status:** Not run

## Test Case: TC-011-05 President cannot leave
**Related Requirement:** FR-011-07, NFR-011-03 (FR-011.1)  
**Preconditions:** Butch is signed in and is the President of Chess Club.

**Steps:**
1. Send `POST /clubs/{chessClubId}/leave`.

The President's tile has no "Leave club" button, so send the request directly, for example from the automated test.

**Expected Result:** The browser is redirected to `/my-clubs`, which says "Make another member President before you leave Chess Club." Butch is still a member and still the President.  
**Status:** Not run

## Test Case: TC-011-06 President hands over the presidency
**Related Requirement:** FR-011-08, NFR-011-03 (FR-011.1)  
**Preconditions:** Butch is signed in and is the President of Chess Club. Priya is its Treasurer.

**Steps:**
1. Open `/my-clubs`.
2. On Chess Club's tile, enter 022222222 in the WSU ID field.
3. Click "Make President" and confirm.

**Expected Result:** The browser is redirected to `/my-clubs`, which says "Priya Patel is now President of Chess Club. You are now Vice President." Butch's tile says "Officer: Vice President" and now has "Leave club". Priya is the President. Priya has the notification "You are now President of Chess Club." and Butch has "You are now Vice President of Chess Club."  
**Status:** Not run

## Test Case: TC-011-07 Handover with a WSU ID that can't be used
**Related Requirement:** FR-011-09 (FR-011.1)  
**Preconditions:** Butch is signed in and is the President of Chess Club. Priya is its Treasurer. Alex is not a member.

**Steps:**
1. On Chess Club's tile, submit "Make President" with the WSU ID left blank.
2. Submit it with 099999999.
3. Submit it with 033333333 (Alex).
4. Submit it with 011111111 (Butch).

**Expected Result:** Each step redirects to `/my-clubs` with the error on Chess Club's tile and the typed WSU ID still in the field: step 1 "Please enter a WSU ID.", step 2 "No student found with that WSU ID.", step 3 "This student is not a member of Chess Club.", and step 4 "You are already the President of Chess Club." Afterwards Butch is still the President, Priya is still Treasurer, and no notification was created.  
**Status:** Not run

## Test Case: TC-011-08 Only the President can hand over the presidency
**Related Requirement:** NFR-011-01, NFR-004-01 (FR-011.1)  
**Preconditions:** Priya is signed in and is Treasurer of Chess Club. Butch is its President.

**Steps:**
1. Send `POST /clubs/{chessClubId}/transfer` with the WSU ID 022222222.

Only the President's tile has the form, so send the request directly, for example from the automated test.

**Expected Result:** The request is refused with HTTP 403. Butch is still the President and Priya is still Treasurer.  
**Status:** Not run

## Test Case: TC-011-09 Administrator and signed-out visitors
**Related Requirement:** NFR-011-04, FR-009-15, FR-010-05 (FR-011.1)  
**Preconditions:** Chess Club is as in the test data.

**Steps:**
1. As the administrator, open `/my-clubs`.
2. As the administrator, send `POST /clubs/{chessClubId}/leave` and `POST /clubs/{chessClubId}/transfer` with the WSU ID 022222222.
3. Signed out, open `/my-clubs`.

**Expected Result:** Steps 1 and 2 are refused with HTTP 403, and Chess Club's members and roles are unchanged. Step 3 redirects to the sign-in page.  
**Status:** Not run

## Test Case: TC-011-10 Tiles show the actions that fit the role
**Related Requirement:** FR-011-05, FR-011-03 (FR-011.2)  
**Preconditions:** Butch is the President of Chess Club, Priya its Treasurer and Alex a Regular Member.

**Steps:**
1. As Butch, open `/my-clubs`.
2. As Priya, open `/my-clubs`.
3. As Alex, open `/my-clubs`.

**Expected Result:** Butch's Chess Club tile says "Officer: President" and has "Manage members" and the "Make President" form, and no "Leave club". Priya's has "Manage members" and "Leave club", and no "Make President". Alex's says "Member" and has "Leave club" only. "Manage members" links to `/clubs/{chessClubId}/members`, and the "Leave club" and "Make President" forms ask to confirm before sending.  
**Status:** Not run

## Test Case: TC-011-11 Header links to My Clubs
**Related Requirement:** FR-011-01, NFR-011-04 (FR-011.2)  
**Preconditions:** Butch has a student profile.

**Steps:**
1. As Butch, open `/` and `/clubs/search`.
2. As the administrator, open `/`.

**Expected Result:** In step 1, the header on both pages has a "My Clubs" link to `/my-clubs`, just before "My Club Requests". In step 2, the header has no "My Clubs" link.  
**Status:** Not run
