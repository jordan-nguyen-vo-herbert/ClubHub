package com.clubhub.dto;

import jakarta.validation.constraints.NotNull;

public record AttendanceEntryRequest(
        @NotNull Long studentId,
        @NotNull Boolean attended
) {}
