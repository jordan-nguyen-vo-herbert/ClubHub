package com.clubhub.controller;

import com.clubhub.dto.AnalyticsResponse;
import com.clubhub.entities.Club;
import com.clubhub.repository.ClubRepository;
import com.clubhub.service.AnalyticsService;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ClubRepository clubRepository;
    private final ClubPermissions clubPermissions;

    public AnalyticsController(
            AnalyticsService analyticsService,
            ClubRepository clubRepository,
            ClubPermissions clubPermissions) {

        this.analyticsService = analyticsService;
        this.clubRepository = clubRepository;
        this.clubPermissions = clubPermissions;
    }

    /**
     * Retrieves analytics for a specific club.
     *
     * Only club officers and administrators are allowed to access
     * the analytics for that club.
     */
    @GetMapping("/clubs/{clubID}/analytics")
    public ResponseEntity<AnalyticsResponse> getClubAnalytics(
            @PathVariable Long clubID,
            @AuthenticationPrincipal ClubHubPrincipal principal) {

        // Find the requested club.
        // Return 404 if the club does not exist.
        Club club = clubRepository.findById(clubID)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Club not found"));

        // Check whether the current user is allowed to manage this club.
        // This permits officers and administrators, but rejects regular members.
        clubPermissions.requireManager(
                club, 
                principal,
                "You must be a club officer or administrator to view analytics"
        );

        // Retrieve the analytics after the permission check succeeds.
        AnalyticsResponse response = analyticsService.getClubAnalytics(clubID);

        return ResponseEntity.ok(response);
    }
}