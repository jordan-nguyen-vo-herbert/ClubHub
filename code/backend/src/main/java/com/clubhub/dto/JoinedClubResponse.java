package com.clubhub.dto;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.ClubStatus;

/**
 * One club the signed-in student belongs to, for the My clubs page.
 * canManage is worked out on the server so the page never decides who is an officer.
 */
public record JoinedClubResponse(
        Long clubID,
        String clubName,
        AreaOfInterest areaOfInterest,
        ClubStatus status,
        ClubRole role,
        boolean canManage) {
}
