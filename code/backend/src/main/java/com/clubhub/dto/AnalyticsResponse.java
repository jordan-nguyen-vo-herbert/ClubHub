package com.clubhub.dto;

public record AnalyticsResponse(
        long memberAttendance,
        long nonMemberAttendance,
        long totalAttendance,
        long totalMembers,
        String message
) {
}