package com.clubhub.repository;

import com.clubhub.entities.Attendance;
import com.clubhub.entities.Event;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository
        extends JpaRepository<Attendance, Long> {

    // Retrieve all attendance records for an event
    List<Attendance> findByEvent(Event event);

    // Find an existing record for a particular student and event
    Optional<Attendance> findByEventAndStudent_Id(
            Event event, Long studentId);
    
    //Deleting a club deletes the attendance on its events first
    // Spring writes the delete from the method name, the caller runs it in a transaction
    void deleteByEventIn(List<Event> events);
        
    // Count students who actually attended events belonging to this club
    @Query("""
        SELECT COUNT(a)
        FROM Attendance a
        WHERE a.event.club.clubID = :clubID
        AND a.attended = true
        """)
    long countAttendedByClub(@Param("clubID") Long clubID);

    // Count all attendance records, including absences
    @Query("""
        SELECT COUNT(a)
        FROM Attendance a
        WHERE a.event.club.clubID = :clubID
        """)
    long countRecordsByClub(@Param("clubID") Long clubID);
}
