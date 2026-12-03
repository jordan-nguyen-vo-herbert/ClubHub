package com.clubhub.controller;

import com.clubhub.dto.EventForm;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.dto.AttendanceEntryRequest;
import com.clubhub.dto.AttendanceResponse;
import com.clubhub.entities.Attendance;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.dto.EventResponse;

import jakarta.validation.Valid;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@RestController
public class EventController {

    private final EventRepository eventRepository;
    private final ClubRepository clubRepository;
    private final StudentRepository studentRepository;
    private final MemberRepository memberRepository;
    private final AttendanceRepository attendanceRepository;

    public EventController(
            EventRepository eventRepository,
            ClubRepository clubRepository,
            StudentRepository studentRepository,
            MemberRepository memberRepository,
            AttendanceRepository attendanceRepository) {

        this.eventRepository = eventRepository;
        this.clubRepository = clubRepository;
        this.studentRepository = studentRepository;
        this.memberRepository = memberRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @PostMapping("/clubs/{clubID}/events")
    public ResponseEntity<?> createEvent(
            @PathVariable Long clubID,
            @Valid @ModelAttribute EventForm form,
            BindingResult bindingResult,
            @AuthenticationPrincipal StudentPrincipal principal) {

        // 1. Check submitted form data
        if (bindingResult.hasErrors()) {
            Map<String, String> errors = new HashMap<>();

            bindingResult.getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage())
            );

            return ResponseEntity.badRequest().body(errors);
        }

        // 2. Find the signed-in student
        Student student = studentRepository.findById(principal.getStudentId())
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found"
                    )
                );

        // 3. Find the club
        Club club = clubRepository.findById(clubID)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Club not found"
                    )
                );

        // 4. Check that the student is an officer of this club
        Optional<Member> membership =
                memberRepository.findByStudentAndClub(student, club);

        if (membership.isEmpty()
                || membership.get().getRole() == ClubRole.REGULARMEMBER) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only club officers can create events"
            );
        }

        // 5. Create the Event object
        Event event = new Event();

        event.setTitle(form.getTitle());
        event.setDescription(form.getDescription());
        event.setEventDate(form.getEventDate());
        event.setEventTime(form.getEventTime());
        event.setLocation(form.getLocation());

        // Associate the event with its club and creator
        event.setClub(club);
        event.setCreatedBy(student);

        // 6. Save the event in PostgreSQL
        Event savedEvent = eventRepository.save(event);

        // 7. Return the generated event ID
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savedEvent.getEventID());
    }
    @GetMapping("/clubs/{clubID}/events")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getClubEvents(
            @PathVariable Long clubID) {

        // 1. Find the club
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Club not found"
                )
            );
        // 2. Retrieve events from the database
        List<Event> events =
            eventRepository.findByClubOrderByEventDateAscEventTimeAsc(club);

        // 3. Convert Event entities into EventResponse DTOs
        List<EventResponse> response = events.stream()
            .map(EventResponse::from)
            .toList();

        // 4. Return the response
        return ResponseEntity.ok(response);
    }
    private void checkOfficerPermission(
        Student student, Club club) {

        Optional<Member> membership =
            memberRepository.findByStudentAndClub(student, club);

        if (membership.isEmpty()
            || membership.get().getRole() == ClubRole.REGULARMEMBER) {

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only club officers can manage attendance"
            );
        }
    }

    @GetMapping("/clubs/{clubID}/events/{eventID}/attendance")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getAttendance(
            @PathVariable Long clubID,
            @PathVariable Long eventID,
            @AuthenticationPrincipal StudentPrincipal principal) {

    // Find the signed-in student
        Student officer = studentRepository.findById(
            principal.getStudentId()
        ).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Student not found"
            )
        );

    // Find the club
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Club not found"
                )
            );

    // Check officer permissions
        checkOfficerPermission(officer, club);

    // Find the event
        Event event = eventRepository.findById(eventID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Event not found"
                )
            );

    // Make sure the event belongs to this club
        if (!event.getClub().getClubID().equals(clubID)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Event not found"
            );
        }

    // Retrieve all club members
        List<Member> members = memberRepository.findByClub(club);

    // Retrieve existing attendance records
        List<Attendance> records =
            attendanceRepository.findByEvent(event);

    // Map student IDs to their attendance status
        Map<Long, Boolean> attendanceMap = records.stream()
            .collect(Collectors.toMap(
                    a -> a.getStudent().getId(),
                    Attendance::isAttended
            ));

    // Build the response
        List<AttendanceResponse> response = new ArrayList<>();

        for (Member member : members) {

            Student student = member.getStudent();

            boolean attended = attendanceMap.getOrDefault(
                student.getId(), false
            );

            response.add(new AttendanceResponse(
                student.getId(),
                student.getFirstName(),
                student.getLastName(),
                attended
            ));
        }

        return ResponseEntity.ok(response);
    }

    @PutMapping("/clubs/{clubID}/events/{eventID}/attendance")
    @Transactional
    public ResponseEntity<?> recordAttendance(
        @PathVariable Long clubID,
        @PathVariable Long eventID,
        @Valid @RequestBody List<@Valid AttendanceEntryRequest> requests,
        @AuthenticationPrincipal StudentPrincipal principal) {

    // 1. Find the signed-in student
        Student officer = studentRepository.findById(
            principal.getStudentId()
        ).orElseThrow(() ->
            new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Student not found"
            )
        );

    // 2. Find the club
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Club not found"
            )
        );

    // 3. Check officer permissions
        checkOfficerPermission(officer, club);

    // 4. Find the event
        Event event = eventRepository.findById(eventID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Event not found"
            )
        );

    // 5. Make sure the event belongs to this club
        if (!event.getClub().getClubID().equals(clubID)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Event not found"
            );
        }

    // 6. Retrieve all members of the club
        List<Member> members = memberRepository.findByClub(club);

    // 7. Check that the submitted student IDs are valid and unique
        Set<Long> submittedIDs = new HashSet<>();

        for (AttendanceEntryRequest request : requests) {

            if (!submittedIDs.add(request.studentId())) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Duplicate student ID in attendance submission"
                );
            }
        }

        Set<Long> clubMemberIDs = members.stream()
            .map(member -> member.getStudent().getId())
            .collect(Collectors.toSet());

    // Require one attendance selection for every club member
        if (!submittedIDs.equals(clubMemberIDs)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Attendance must be submitted for every club member"
            );
        }

    // 8. Retrieve existing attendance records
        List<Attendance> existingRecords =
            attendanceRepository.findByEvent(event);

        Map<Long, Attendance> existingMap = existingRecords.stream()
            .collect(Collectors.toMap(
                    a -> a.getStudent().getId(),
                    a -> a
            ));

    // 9. Create new records or update existing ones
        List<Attendance> recordsToSave = new ArrayList<>();

        for (Member member : members) {

            Student student = member.getStudent();

            AttendanceEntryRequest request = requests.stream()
                .filter(r -> r.studentId().equals(student.getId()))
                .findFirst()
                .orElseThrow();

            Attendance attendance = existingMap.get(student.getId());

            if (attendance == null) {

                attendance = new Attendance(
                    event,
                    student,
                    request.attended()
                );

            } else {

                attendance.setAttended(request.attended());
            }

            recordsToSave.add(attendance);
        }

    // 10. Save all attendance records
        attendanceRepository.saveAll(recordsToSave);

        return ResponseEntity.ok(
            "Attendance successfully recorded"
        );
    }
}