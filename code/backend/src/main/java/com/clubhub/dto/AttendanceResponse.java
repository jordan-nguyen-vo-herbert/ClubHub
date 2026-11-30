package com.clubhub.dto;

public record AttendanceResponse(
        Long studentId,
        String firstName,
        String lastName,
        boolean attended
) {}
