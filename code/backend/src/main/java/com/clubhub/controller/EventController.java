package com.clubhub.controller;

import com.clubhub.dto.EventForm;
import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;
import com.clubhub.service.NotificationService;
import com.clubhub.dto.AttendanceEntryRequest;
import com.clubhub.dto.AttendanceResponse;
import com.clubhub.entities.Attendance;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.dto.EventResponse;

import jakarta.validation.Valid;

import java.time.Duration;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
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

    // Longest event that may run past midnight, e.g. 22:00 to 01:00 is 3 hours
    static final Duration LONGEST_OVERNIGHT_EVENT = Duration.ofHours(12);

    private final EventRepository eventRepository;
    private final ClubRepository clubRepository;
    private final MemberRepository memberRepository;
    private final AttendanceRepository attendanceRepository;
    // The one officer-or-administrator check, shared with ClubController (NFR-009-02)
    private final ClubPermissions clubPermissions;
    // In-app notifications for the club's members (FR-005-01)
    private final NotificationService notificationService;

    public EventController(
            EventRepository eventRepository,
            ClubRepository clubRepository,
            MemberRepository memberRepository,
            AttendanceRepository attendanceRepository,
            ClubPermissions clubPermissions,
            NotificationService notificationService) {

        this.eventRepository = eventRepository;
        this.clubRepository = clubRepository;
        this.memberRepository = memberRepository;
        this.attendanceRepository = attendanceRepository;
        this.clubPermissions = clubPermissions;
        this.notificationService = notificationService;
    }

    @PostMapping("/clubs/{clubID}/events")
    public ResponseEntity<?> createEvent(
            @PathVariable Long clubID,
            @Valid @ModelAttribute EventForm form,
            BindingResult bindingResult,
            @AuthenticationPrincipal ClubHubPrincipal principal) {

        // 1. Check submitted form data
        if (bindingResult.hasErrors()) {
            Map<String, String> errors = new HashMap<>();

            bindingResult.getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage())
            );

            return ResponseEntity.badRequest().body(errors);
        }

        // An end time is optional, but when given it has to come after the start
        if (form.getEndTime() != null && form.getEventTime() != null
                && !endsAfterStart(form.getEventTime(), form.getEndTime())) {
            return ResponseEntity.badRequest().body(Map.of("endTime", "End time must be after the start time"));
        }

        // 2. Find the signed-in student, an event needs one as its creator
        // SecurityConfig refuses the administrator here (FR-009-15), so this only fails if the profile is missing
        Student student = clubPermissions.studentOf(principal)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "No profile for the signed-in student"
                    )
                );

        // 3. Find the club
        Club club = clubRepository.findById(clubID)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Club not found"
                    )
                );

        // 4. Check that the student is an officer of this club (FR-009-12)
        clubPermissions.requireManager(club, principal, "Only club officers can create events");

        // 5. Create the Event object
        Event event = new Event();

        event.setTitle(form.getTitle());
        event.setDescription(form.getDescription());
        event.setEventDate(form.getEventDate());
        event.setEventTime(form.getEventTime());
        event.setEndTime(form.getEndTime());
        event.setLocation(form.getLocation());

        // Associate the event with its club and creator
        event.setClub(club);
        event.setCreatedBy(student);

        // 6. Save the event in PostgreSQL
        Event savedEvent = eventRepository.save(event);

        // 7. Notify every member of the club, the officer who created it too (FR-005-01, #67)
        notificationService.eventCreated(club, savedEvent);

        // 8. Return the generated event ID
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savedEvent.getEventID());
    }
    @GetMapping("/clubs/{clubID}/events")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getClubEvents(
            @PathVariable Long clubID,
            @AuthenticationPrincipal ClubHubPrincipal principal) {

        Club club = clubRepository.findById(clubID)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Club not found"));

        clubPermissions.requireViewer(club, principal);

        List<Event> events =
            eventRepository.findByClubOrderByEventDateAscEventTimeAsc(club);

        List<EventResponse> response = events.stream()
            .map(EventResponse::from)
            .toList();

        return ResponseEntity.ok(response);
}

    @GetMapping("/clubs/{clubID}/events/{eventID}/attendance")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getAttendance(
            @PathVariable Long clubID,
            @PathVariable Long eventID,
            @AuthenticationPrincipal ClubHubPrincipal principal) {

    // Find the club
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Club not found"
                )
            );

    // Check officer permissions
        clubPermissions.requireManager(
            club,
            principal,
            "Only club officers or administrators can manage attendance"
        );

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
        @AuthenticationPrincipal ClubHubPrincipal principal) {

    // 1. Find the club
        Club club = clubRepository.findById(clubID)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Club not found"
            )
        );

    // 2. Check officer permissions, before anything else is read
        clubPermissions.requireManager(
            club,
            principal,
            "Only club officers or administrators can manage attendance"
        );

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

    /**
     * Whether an event's end comes after its start. An end earlier than the start means the event runs past
     * midnight into the next day, e.g. 22:00 to 01:00, but only up to 12 hours, so a typo like 18:00 to 17:00
     * (23 hours) is still refused. The same start and end time is refused too.
     *
     * @param start the event's start time
     * @param end   the event's end time
     * @return true if the end is later the same day, or early the next morning
     */
    static boolean endsAfterStart(LocalTime start, LocalTime end) {
        if (end.isAfter(start)) {
            return true;
        }
        Duration overnight = Duration.between(start, end).plusDays(1);
        return overnight.compareTo(LONGEST_OVERNIGHT_EVENT) <= 0;
    }
}