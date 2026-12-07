# Minutes of Meeting: Sprint 3 Review and Presentation Rehearsal

## Meeting Information
- Date: 2026-12-06
- Time: 5:00 PM, on Zoom
- Type: Sprint Review and Presentation Rehearsal

## Attendees
- Jordan Nguyen-Vo Herbert (organizer)
- Yohann Sharma
- Daniel Diyali
- Tirth Shah

## Absent
- None

## Agenda
1. Walkthrough of the presentation slides
2. The class, collaboration and sequence diagrams
3. The live demo: structure, roles and setup
4. Last-minute features and the final pull requests
5. The Railway deployment and demo data

## Discussion Summary

### Topic 1: Presentation Walkthrough
- Jordan walked through the slides. They take about 6 of the presentation's 10 minutes, and the live demo takes the other 4.
- In Sprints 1 and 2 each member specialized in one role. After that the team rotated roles, so code reviews became more substantial.
- The slides cover the functional and non-functional requirements delivered over the three sprints (profiles, club registration, sign-in, member management and site improvements), the software architecture (mostly Java, with Spring Boot as the framework) and the use case diagram.
- Testing is mainly JUnit, with JaCoCo added for code coverage: about 90% of lines and 78% of branches.

### Topic 2: Diagrams
- The class diagram still shows features that were planned but not built, so it needs updating. Yohann will update it.
- The team reviewed the collaboration and sequence diagrams for student profile creation. The sequence diagram slide will be reformatted to match the other diagrams, and Daniel will present it along with testing.
- The Project Repository part has about 30 seconds, so it will be a screenshot of the repository.

### Topic 3: Live Demo
- The demo runs on the Railway deployment within 4 minutes: about 3 minutes of student features (Yohann), then about 1 minute of administrator features (Tirth).
- It follows a typical student's path through the site: creating a profile, finding a club and using its pages.
- Both presenters use the same Railway database, so data created in the student part is still there for the administrator part. Each presenter signs in with their own account (student or administrator), and they switch screen sharing between parts.
- Jordan advised using separate browser windows instead of tabs, to avoid sign-in problems with Spring Security.
- Jordan created a demo student account, and the administrator sign-in for the Railway site was shared with the presenters. Neither set of credentials is recorded in these minutes.
- Yohann asked Jordan to accept his club request and make him an officer for the demo. Tirth offered to change Yohann's role with the administrator account.
- Jordan will add timing cues to the PowerPoint so each part stays on time.
- The team will watch the first group's presentation on Zoom to see the format before presenting.

### Topic 4: Last-Minute Features and Pull Requests
- Daniel proposed adding an end time to events. It wasn't in the original specification, but it is a small change. Jordan approved it and suggested the last-minute features branch.
- Daniel will also add profile pictures for clubs and finish member management for officers, with some permissions limited to presidents. He plans two more pull requests by 7:00 PM.
- Jordan described the presidency handover from the last-minute features: a president enters another member's WSU ID to hand over the club, for example before graduating.
- Jordan's pull requests were waiting on approval and on merge conflicts with the front-end redesign in the HTML files and `styles.css`. Jordan planned to resolve the conflicts and merge them.

### Topic 5: Railway and Demo Data
- Once the last pull requests merge, Jordan redeploys the site on Railway and sends the team the link.
- Jordan creates a few student profiles and about 10 clubs. Yohann adds the rest of the data the demo needs after the merges.

## Decisions Made
- Presentation parts: Jordan presents the slides, Daniel presents the sequence diagram and testing, Yohann presents the student part of the live demo and Tirth the administrator part.
- The Project Repository part uses a screenshot.
- Event end times are added as a small change outside the original specification.
- The live demo runs on Railway, with shared data and a separate account for each presenter.
- The team attends the first group's presentation before its own.

## Action Items
- Jordan: Update the PowerPoint with a screenshot of the repository and the reformatted sequence diagram slide.
- Jordan: Put a copy of the PowerPoint in the shared folder.
- Jordan: Merge the pull requests and resolve any remaining conflicts.
- Jordan: Redeploy the site on Railway and send the team the link.
- Jordan: Create a few student profiles and about 10 clubs for the demo.
- Jordan: Add the PowerPoint and the meeting minutes to the Sprint 3 report.
- Daniel: Present the sequence diagram and testing.
- Daniel: Add event end times, club profile pictures and member management for officers, and open the remaining pull requests by 7:00 PM tonight.
- Yohann: Update the class diagram and share it in the Zoom chat.
- Yohann: Prepare a list of features to show, set up the Zoom link, and practice the demo with Tirth at 7:30 PM.
- Yohann: Add the demo data after all pull requests are merged.
- Tirth: Present the administrator part of the demo, and practice it with Yohann at 7:30 PM.

## Risks / Blockers
- The last features land the evening before the presentation, which leaves little time to test them on Railway.
- The demo hasn't been timed against its 4-minute limit yet.
- The demo data can only be added after the final merges and redeploy.
- The class diagram is out of date until Yohann's update is on the slide.

## Next Meeting
- Sunday, 2026-12-06, 7:30 PM, on Zoom: demo practice (Yohann and Tirth)
- Monday, 2026-12-07, on Zoom: the first group's presentation, then the team's at 12:20 PM

### Planned Topics
- Time the live demo against the 4-minute limit
- Run through the whole 10-minute presentation

## Leadership Notes

### What Went Well
- Everyone has a clear part in the presentation and the demo.
- The slides cover all three sprints, the diagrams and the testing results.

### What Can Improve
- Features were still being added the evening before the presentation.
- The class diagram drifted from the code. Updating diagrams along with the code would have avoided a last-minute fix.

### Follow Up
- Add the event end time to the events specification, since it was added outside it.
- Separate windows of the same browser share one sign-in. Signing in to a second account at the same time needs a private window or another browser.
- By 6:00 PM, #100 and #101 were merged, and Daniel's event end time was on the last-minute features branch, still without a pull request.
