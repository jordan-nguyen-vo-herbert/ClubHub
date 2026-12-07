# Feature Requirements

My Clubs (FR-011, #TBD), on the board as FR-011.1 Back End: My Clubs, leaving and presidency transfer (#TBD) and FR-011.2 Front End: My Clubs page (#TBD). A signed-in student gets one page for every club they belong to. Each club is a tile with its details, the student's role in it, its upcoming events and the actions that fit that role. From the same page a member can leave a club, and the club's President can hand the presidency to another member.

**Decisions made in this spec:**
- **"Owner" means the President**, the member who runs the club. `Club.founder` stays the record of who registered the club, which My Club Requests and the approval notices use, and it never changes.
- **The presidency is handed over by WSU ID**, typed in the same way an officer adds a member (FR-004-01).
- **Upcoming events come from FR-005.1 (#66)**, which already stores events. Until FR-005.3 (#68) gives officers a form to create them, every tile says there are no upcoming events. The tiles fill in once it ships, with no change here.
- **One idea from the Sept 20 brainstorm comes into scope.** `mission.md` listed officer transitions as out of scope. Only the presidency changes hands here; the administrator still sets every other role (FR-009-11).

## User Story: US-11

**As a** student who belongs to clubs,  
**I need** one page with all of my clubs, my role in each and what is coming up,  
**so that** I can follow and manage my clubs in one place.

## User Story: US-11.1 (FR-011.1 Back End: My Clubs, leaving and presidency transfer, #TBD)

**As a** club member,  
**I need** to leave a club I no longer take part in, and, as its President, to hand the presidency to another member,  
**so that** every club is run by a President who is still involved.

## User Story: US-11.2 (FR-011.2 Front End: My Clubs page, #TBD)

**As a** student,  
**I need** my clubs shown as tiles with my role and the next events,  
**so that** I can see at a glance what I belong to and what is next.

### Details and Assumptions
- Needs FR-004 (members), FR-005.1 (events), FR-009.1 (roles and club approval) and FR-010 (sign-in).
- Only approved clubs get a tile. A club the student registered appears once the administrator approves it; until then it is on My Club Requests (FR-002-07).
- The student who registers a club is saved as its President (FR-004-05), so they hand over the presidency like any other President.
- Only students belong to clubs. The administrator has no student profile.

## Functional Requirement: FR-011-01
A signed-in student shall see My Clubs at `/my-clubs`, with one tile for each approved club they are a member of, sorted by club name. A student with no approved clubs shall see that they are not in any clubs yet, with a link to club search. (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-02
Each tile shall show the club's name, linking to its club page, its area of interest, its description and its number of members. (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-03
Each tile shall show the student's role in that club: "Member" for a Regular Member, or "Officer: " followed by the role for an officer, for example "Officer: Treasurer". (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-04
Each tile shall list the club's next three events dated today or later, soonest first, each with its title, date, time and location. "Today" is the date in Pullman (Pacific time). A club with no upcoming events shall say so. (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-05
Each tile shall offer only the actions that fit the student's role: an officer gets a link to the club's member management page (FR-004.2), every member except the President can leave the club, and the President can hand over the presidency. (FR-011.2)

## Functional Requirement: FR-011-06
A member who is not the President shall be able to leave a club after confirming. Their membership is deleted, My Clubs confirms it, and they can later ask to join again (FR-004-04). Leaving sends no notification. (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-07
The President shall not be able to leave a club. My Clubs shall tell them to make another member President first, and nothing changes. (FR-011.1)

## Functional Requirement: FR-011-08
The President shall be able to make another member of the club President by entering that member's WSU ID and confirming. That member becomes President, the previous President becomes Vice President, and both are notified of their new role, as when the administrator changes a role (FR-005-05). (FR-011.1, FR-011.2)

## Functional Requirement: FR-011-09
A handover shall be refused when the WSU ID is blank, belongs to no student, belongs to a student who is not a member of the club, or is the President's own. The error message shall appear on that club's tile with the typed WSU ID still in the field, and nothing changes. (FR-011.1, FR-011.2)

## Non-Functional Requirement: NFR-011-01
Only the club's current President shall be able to hand over its presidency. Anyone else, including the club's other officers, shall be refused with HTTP 403, checked on the server before anything changes (NFR-004-01).

## Non-Functional Requirement: NFR-011-02
Every action shall be done by the signed-in student, taken from the sign-in and never from a form field or URL (NFR-004-02). The URL names only the club, so a student can only leave for themselves and only hand over a presidency they hold.

## Non-Functional Requirement: NFR-011-03
A club shall always have exactly one President (FR-009-11). Leaving and handing over shall keep this true, and the handover shall use the same code as the administrator's role change, so the two can't apply different rules.

## Non-Functional Requirement: NFR-011-04
The administrator, who has no student profile, shall be refused My Clubs, leaving and handing over with HTTP 403 (FR-009-15). A signed-out visitor shall be sent to the sign-in page (FR-010-05).

## Non-Functional Requirement: NFR-011-05
An automated test shall cover each scenario below.

## Acceptance Criteria

### FR-011.1 Back End: My Clubs, leaving and presidency transfer (#TBD)

```gherkin
Feature: Back End: My Clubs, leaving and presidency transfer

Scenario: Student sees their clubs and their role in each
Given Priya is Treasurer of Chess Club and a Regular Member of Hiking Club
And Priya registered Robotics Club, which is still pending
When Priya opens My Clubs
Then Priya sees Chess Club and then Hiking Club
And Chess Club says "Officer: Treasurer" and Hiking Club says "Member"
And Robotics Club is not shown
```

```gherkin
Scenario: Student who is in no clubs
Given Alex is not a member of any club
When Alex opens My Clubs
Then the page says Alex is not in any clubs yet and links to club search
```

```gherkin
Scenario: Tile shows the next three upcoming events
Given Chess Club has events yesterday, today, in 2 days, in 5 days and in 9 days
And Hiking Club has no events
When Priya opens My Clubs
Then Chess Club lists the events of today, in 2 days and in 5 days, in that order
And Hiking Club says there are no upcoming events
```

```gherkin
Scenario: Member leaves a club
Given Priya is a Regular Member of Hiking Club
When Priya leaves Hiking Club
Then Priya is no longer a member and My Clubs says "You left Hiking Club."
And nobody is notified
And Priya can ask to join Hiking Club again
```

```gherkin
Scenario: President cannot leave
Given Butch is the President of Chess Club
When Butch tries to leave Chess Club
Then My Clubs says "Make another member President before you leave Chess Club."
And Butch is still the President
```

```gherkin
Scenario: President hands over the presidency
Given Butch is the President of Chess Club and Priya is its Treasurer
When Butch enters Priya's WSU ID and confirms
Then Priya is the President and Butch is Vice President
And Priya and Butch are each notified of their new role
```

```gherkin
Scenario: Handover with a WSU ID that can't be used
Given Butch is the President of Chess Club, Priya is its Treasurer, and Alex is not a member
When Butch enters a blank WSU ID, a WSU ID no student has, Alex's WSU ID or Butch's own
Then each is refused with its error message on Chess Club's tile
And Butch is still the President and Priya is still Treasurer
```

```gherkin
Scenario: Only the President can hand over the presidency
Given Priya is Treasurer of Chess Club, whose President is Butch
When Priya sends a handover with Priya's own WSU ID
Then the request is refused with HTTP 403
And Butch is still the President
```

```gherkin
Scenario: Administrator and signed-out visitors
Given the administrator is signed in
When the administrator opens My Clubs, or sends a leave or handover request
Then each request is refused with HTTP 403
And a signed-out visitor who opens My Clubs is sent to the sign-in page
```

### FR-011.2 Front End: My Clubs page (#TBD)

```gherkin
Feature: Front End: My Clubs page

Scenario: Tiles show the actions that fit the role
Given Butch is the President of Chess Club, Priya is its Treasurer and Alex is a Regular Member
When each of them opens My Clubs
Then Butch's tile has "Manage members" and the "Make President" form, and no "Leave club" button
And Priya's tile has "Manage members" and "Leave club"
And Alex's tile has "Leave club" and no "Manage members"
And "Leave club" and "Make President" ask to confirm before sending
```

```gherkin
Scenario: Header links to My Clubs
Given a student is signed in
When they open any page
Then the header has a "My Clubs" link to /my-clubs
And the administrator's header has no "My Clubs" link
```
