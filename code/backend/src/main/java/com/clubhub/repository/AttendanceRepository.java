package com.clubhub.repository;

import com.clubhub.entities.Attendance;
import com.clubhub.entities.Event;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository
        extends JpaRepository<Attendance, Long> {

    // Retrieve all attendance records for an event
    List<Attendance> findByEvent(Event event);

    // Find an existing record for a particular student and event
    Optional<Attendance> findByEventAndStudent_Id(
            Event event, Long studentId);
}
