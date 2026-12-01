package com.clubhub.dto;

import java.time.Instant;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.ClubStatus;

// One club registration on the admin review page (FR-009-03), built by AdminController.toReviewResponse
// Only the founder's name and email, not the whole Student entity (which has the password)
// meetingInfo, facultyAdvisor and submittedAt may be null, rejectionReason and reviewedAt are null while pending
public record ClubReviewResponse(
    Long clubID,
    String clubName,
    AreaOfInterest areaOfInterest,
    String description,
    String meetingInfo,
    String facultyAdvisor,
    String contactEmail,
    Instant submittedAt,
    ClubStatus status,
    String rejectionReason,
    Instant reviewedAt,
    String founderName,
    String founderEmail,
    int memberCount
) {}
