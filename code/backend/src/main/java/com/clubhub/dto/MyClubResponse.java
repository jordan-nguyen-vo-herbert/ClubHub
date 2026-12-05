package com.clubhub.dto;

import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;

import java.util.List;

// One tile on My Clubs, FR-011 (specs/features/my-clubs/): the club, the student's role in it, and what's coming up
// Built from the student's own membership, so the page never sees a Student entity (which has the password)
public record MyClubResponse(
        Long clubID,
        String clubName,
        String area, // the area of interest's display name, e.g. "Gaming"
        String description,
        long memberCount,
        String roleLabel, // "Member", or "Officer: " and the role, e.g. "Officer: Treasurer" (FR-011-03)
        boolean officer, // shows "Manage members" (FR-011-05)
        boolean president, // shows "Make President" instead of "Leave club" (FR-011-05, FR-011-07)
        List<EventResponse> upcomingEvents // at most three, soonest first (FR-011-04)
) {
    /**
     * Builds the tile for one of the student's memberships.
     *
     * @param member         the signed-in student's membership in the club
     * @param memberCount    how many members the club has
     * @param upcomingEvents the club's next events, already limited to three
     * @return the tile
     */
    public static MyClubResponse from(Member member, long memberCount, List<EventResponse> upcomingEvents) {
        Club club = member.getClub();
        ClubRole role = member.getRole();
        return new MyClubResponse(
                club.getClubID(),
                club.getClubName(),
                // The registration form requires an area, but Club doesn't, and one bad row shouldn't break the page
                club.getAreaOfInterest() == null ? null : club.getAreaOfInterest().getArea(),
                club.getDescription(),
                memberCount,
                roleLabel(role),
                role.isOfficer(),
                role == ClubRole.PRESIDENT,
                upcomingEvents
        );
    }

    // A Regular Member's tile says "Member", an officer's says which office they hold (FR-011-03)
    private static String roleLabel(ClubRole role) {
        return role.isOfficer() ? "Officer: " + role.getRole() : "Member";
    }
}
