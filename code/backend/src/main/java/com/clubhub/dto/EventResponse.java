package com.clubhub.dto;

import com.clubhub.entities.Event;
import java.time.LocalDate;
import java.time.LocalTime;

public record EventResponse(
        Long eventID,
        String title,
        String description,
        LocalDate eventDate,
        LocalTime eventTime,
        LocalTime endTime,
        String location
) {
    public static EventResponse from(Event event) {
        return new EventResponse(
                event.getEventID(),
                event.getTitle(),
                event.getDescription(),
                event.getEventDate(),
                event.getEventTime(),
                event.getEndTime(),
                event.getLocation()
        );
    }
}