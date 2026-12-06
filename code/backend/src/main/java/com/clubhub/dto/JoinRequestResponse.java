package com.clubhub.dto;

import com.clubhub.entities.AreaOfInterest;

import java.util.Date;

/**
 * A request to join a club that no officer has answered yet, for the My clubs page.
 */
public record JoinRequestResponse(
        Long clubID,
        String clubName,
        AreaOfInterest areaOfInterest,
        Date requestDate) {
}
