package com.clubhub.controller;

import com.clubhub.dto.ActiveMember;
import com.clubhub.dto.AnalyticsResponse;
import com.clubhub.dto.AttendanceResponse;
import com.clubhub.dto.CalendarDay;
import com.clubhub.dto.EventAttendance;
import com.clubhub.dto.EventResponse;
import com.clubhub.dto.GuestAttendance;
import com.clubhub.entities.Attendance;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Event;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.EventRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;
import com.clubhub.service.AnalyticsService;
import com.clubhub.service.NotificationService;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The browser pages for a club's events and analytics: the events calendar with the add-event form (FR-005.3, #68),
 * taking attendance, and the analytics dashboard (FR-007.2, #70).
 * They read the same data as the JSON endpoints in EventController and AnalyticsController, and their forms send to
 * those endpoints, so the rules for creating events and recording attendance stay in one place.
 */
@Controller
public class ClubPagesController {

    private static final int UPCOMING_LIMIT = 5;

    private static final int MOST_ACTIVE_LIMIT = 5;

    private final ClubRepository clubRepository;

    private final EventRepository eventRepository;

    private final MemberRepository memberRepository;

    private final AttendanceRepository attendanceRepository;

    private final StudentRepository studentRepository;

    private final AnalyticsService analyticsService;

    private final ClubPermissions clubPermissions;

    private final NotificationService notificationService;

    public ClubPagesController(ClubRepository clubRepository, EventRepository eventRepository,
            MemberRepository memberRepository, AttendanceRepository attendanceRepository,
            StudentRepository studentRepository, AnalyticsService analyticsService, ClubPermissions clubPermissions,
            NotificationService notificationService) {
        this.clubRepository = clubRepository;
        this.eventRepository = eventRepository;
        this.memberRepository = memberRepository;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.analyticsService = analyticsService;
        this.clubPermissions = clubPermissions;
        this.notificationService = notificationService;
    }

    /**
     * The events calendar: one month of the club's events, the next few coming up, and for officers a form that
     * adds an event. Anyone who can see the club page can see its calendar.
     *
     * @param clubID    the club
     * @param month     the month to show as yyyy-MM, this month when it's missing or not a real month
     * @param principal the signed-in user
     * @param model     what the page shows
     * @return templates/clubEvents.html
     */
    @GetMapping("/clubs/{clubID}/calendar")
    @Transactional(readOnly = true)
    public String calendar(@PathVariable Long clubID, @RequestParam(required = false) String month,
            @AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        Club club = findClub(clubID);
        clubPermissions.requireViewer(club, principal);
        YearMonth shown = parseMonth(month);
        List<Event> events = eventRepository.findByClubOrderByEventDateAscEventTimeAsc(club);
        boolean canManage = clubPermissions.canManage(club, principal);
        LocalDate today = LocalDate.now();

        model.addAttribute("club", club);
        model.addAttribute("month", shown.atDay(1));
        model.addAttribute("previousMonth", shown.minusMonths(1).toString());
        model.addAttribute("nextMonth", shown.plusMonths(1).toString());
        model.addAttribute("weeks", calendarWeeks(shown, events, today));
        model.addAttribute("upcoming", events.stream()
                .filter(event -> !event.getEventDate().isBefore(today))
                .limit(UPCOMING_LIMIT)
                .map(EventResponse::from)
                .toList());
        model.addAttribute("canManage", canManage);
        model.addAttribute("canAddEvents", canManage && clubPermissions.studentOf(principal).isPresent());
        return "clubEvents";
    }

    /**
     * Taking attendance for one event: every member with a checkbox, ticked if they were already marked present,
     * and any guests who came without being in the club. Officers and the administrator only, the same rule as the
     * attendance endpoint.
     *
     * @param clubID    the club
     * @param eventID   one of the club's events
     * @param principal the signed-in user
     * @param model     what the page shows
     * @return templates/eventAttendance.html
     */
    @GetMapping("/clubs/{clubID}/events/{eventID}/check-in")
    @Transactional(readOnly = true)
    public String checkIn(@PathVariable Long clubID, @PathVariable Long eventID,
            @AuthenticationPrincipal ClubHubPrincipal principal, Model model) {
        Club club = findClub(clubID);
        clubPermissions.requireManager(club, principal, "Only club officers can take attendance");
        Event event = findEvent(club, eventID);
        Set<Long> memberIds = memberIds(club);

        List<AttendanceResponse> rows = new ArrayList<>();
        Map<Long, Boolean> present = new HashMap<>();
        List<GuestAttendance> guests = new ArrayList<>();
        for (Attendance record : attendanceRepository.findByEvent(event)) {
            Student student = record.getStudent();
            if (memberIds.contains(student.getId())) {
                present.put(student.getId(), record.isAttended());
            } else if (record.isAttended()) {
                guests.add(new GuestAttendance(student.getId(), student.getFirstName(), student.getLastName(),
                        student.getStudentNumber()));
            }
        }
        for (Member member : memberRepository.findByClub(club)) {
            Student student = member.getStudent();
            rows.add(new AttendanceResponse(student.getId(), student.getFirstName(), student.getLastName(),
                    present.getOrDefault(student.getId(), false)));
        }
        rows.sort(Comparator.comparing(AttendanceResponse::lastName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AttendanceResponse::firstName, String.CASE_INSENSITIVE_ORDER));
        guests.sort(Comparator.comparing(GuestAttendance::lastName, String.CASE_INSENSITIVE_ORDER));

        model.addAttribute("club", club);
        model.addAttribute("event", EventResponse.from(event));
        model.addAttribute("attendance", rows);
        model.addAttribute("guests", guests);
        model.addAttribute("alreadyRecorded", !present.isEmpty());
        return "eventAttendance";
    }

    /**
     * Adds a guest, a student who came to the event but isn't in the club, by their WSU ID. Guests count toward
     * the club's non-member attendance on the analytics dashboard (FR-007).
     *
     * @param clubID             the club
     * @param eventID            one of the club's events
     * @param studentNumber      the guest's WSU ID
     * @param principal          the signed-in user
     * @param redirectAttributes the message shown back on the attendance page
     * @return a redirect back to the attendance page
     */
    @PostMapping("/clubs/{clubID}/events/{eventID}/guests")
    @Transactional
    public String addGuest(@PathVariable Long clubID, @PathVariable Long eventID,
            @RequestParam(required = false) String studentNumber,
            @AuthenticationPrincipal ClubHubPrincipal principal, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        clubPermissions.requireManager(club, principal, "Only club officers can take attendance");
        Event event = findEvent(club, eventID);
        String back = "redirect:/clubs/" + clubID + "/events/" + eventID + "/check-in";

        if (studentNumber == null || studentNumber.isBlank()) {
            return guestError("Please enter a WSU ID.", studentNumber, redirectAttributes, back);
        }
        Student student = studentRepository.findByStudentNumber(studentNumber.trim()).orElse(null);
        if (student == null) {
            return guestError("No student found with that WSU ID. Guests need a ClubHub profile.", studentNumber,
                    redirectAttributes, back);
        }
        if (memberIds(club).contains(student.getId())) {
            return guestError(student.getFirstName() + " is already a member. Tick them in the list above.",
                    studentNumber, redirectAttributes, back);
        }
        Attendance record = attendanceRepository.findByEventAndStudent_Id(event, student.getId())
                .orElseGet(() -> new Attendance(event, student, true));
        if (record.getAttendanceID() != null && record.isAttended()) {
            return guestError(student.getFirstName() + " is already on the guest list.", studentNumber,
                    redirectAttributes, back);
        }
        record.setAttended(true);
        attendanceRepository.save(record);
        redirectAttributes.addFlashAttribute("guestAdded",
                student.getFirstName() + " " + student.getLastName() + " added as a guest.");
        return back;
    }

    /**
     * Takes a guest off an event's guest list, for when one was added by mistake.
     *
     * @param clubID             the club
     * @param eventID            one of the club's events
     * @param studentId          the guest's student ID
     * @param principal          the signed-in user
     * @param redirectAttributes the message shown back on the attendance page
     * @return a redirect back to the attendance page
     */
    @PostMapping("/clubs/{clubID}/events/{eventID}/guests/{studentId}/remove")
    @Transactional
    public String removeGuest(@PathVariable Long clubID, @PathVariable Long eventID, @PathVariable Long studentId,
            @AuthenticationPrincipal ClubHubPrincipal principal, RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        clubPermissions.requireManager(club, principal, "Only club officers can take attendance");
        Event event = findEvent(club, eventID);
        if (!memberIds(club).contains(studentId)) {
            attendanceRepository.findByEventAndStudent_Id(event, studentId).ifPresent(attendanceRepository::delete);
        }
        redirectAttributes.addFlashAttribute("guestAdded", "Guest removed.");
        return "redirect:/clubs/" + clubID + "/events/" + eventID + "/check-in";
    }

    /**
     * The analytics dashboard: totals from AnalyticsService, attendance for each event that has some, and the
     * members who came most often. Officers and the administrator only, the same rule as the analytics endpoint.
     *
     * @param clubID    the club
     * @param principal the signed-in user
     * @param model     what the page shows
     * @return templates/clubAnalytics.html
     */
    @GetMapping("/clubs/{clubID}/dashboard")
    @Transactional(readOnly = true)
    public String dashboard(@PathVariable Long clubID, @AuthenticationPrincipal ClubHubPrincipal principal,
            Model model) {
        Club club = findClub(clubID);
        clubPermissions.requireManager(club, principal, "Only club officers can view analytics");
        AnalyticsResponse totals = analyticsService.getClubAnalytics(clubID);
        List<Event> events = eventRepository.findByClubOrderByEventDateAscEventTimeAsc(club);
        LocalDate today = LocalDate.now();

        List<EventAttendance> perEvent = new ArrayList<>();
        Map<Long, Long> eventsAttendedByStudent = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        long presentTotal = 0;
        long recordedTotal = 0;
        Set<Long> memberIds = memberIds(club);
        for (Event event : events) {
            List<Attendance> records = attendanceRepository.findByEvent(event);
            if (records.isEmpty()) {
                continue;
            }
            long present = 0;
            long recorded = 0;
            long guests = 0;
            for (Attendance record : records) {
                Student student = record.getStudent();
                boolean member = memberIds.contains(student.getId());
                if (member) {
                    recorded++;
                }
                if (record.isAttended()) {
                    if (member) {
                        present++;
                    } else {
                        guests++;
                    }
                    eventsAttendedByStudent.merge(student.getId(), 1L, Long::sum);
                    names.put(student.getId(), student.getFirstName() + " " + student.getLastName());
                }
            }
            perEvent.add(new EventAttendance(event.getEventID(), event.getTitle(), event.getEventDate(), present,
                    recorded, guests));
            presentTotal += present;
            recordedTotal += recorded;
        }

        List<ActiveMember> mostActive = eventsAttendedByStudent.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(MOST_ACTIVE_LIMIT)
                .map(entry -> new ActiveMember(names.get(entry.getKey()), entry.getValue(),
                        !memberIds.contains(entry.getKey())))
                .toList();
        long maxPresent = perEvent.stream().mapToLong(EventAttendance::total).max().orElse(0);

        model.addAttribute("club", club);
        model.addAttribute("totals", totals);
        model.addAttribute("eventsWithAttendance", perEvent.size());
        model.addAttribute("upcomingCount", events.stream().filter(event -> !event.getEventDate().isBefore(today)).count());
        model.addAttribute("memberAttendance", presentTotal);
        model.addAttribute("guestAttendance", perEvent.stream().mapToLong(EventAttendance::guests).sum());
        model.addAttribute("averageTurnout", recordedTotal == 0 ? 0 : Math.round(presentTotal * 100.0 / recordedTotal));
        model.addAttribute("perEvent", perEvent);
        model.addAttribute("maxPresent", Math.max(maxPresent, 1));
        model.addAttribute("mostActive", mostActive);
        return "clubAnalytics";
    }

    /**
     * Finds a club or answers 404, like the other club pages.
     *
     * @param clubID the club's ID from the URL
     * @return the club
     */
    private Club findClub(Long clubID) {
        return clubRepository.findById(clubID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
    }

    /**
     * Lets the club's President change another member's role from Manage members. The President can make someone
     * Vice President, Treasurer, Secretary or a Regular Member. Handing over the presidency itself stays with
     * MyClubsController's transfer, and the administrator keeps using AdminController for everything.
     *
     * @param clubID             the club
     * @param memberID           the membership whose role changes (Member's ID, not the student's)
     * @param role               the new role's name, e.g. TREASURER
     * @param principal          the signed-in user, who must be the club's President
     * @param redirectAttributes the result message for the member management page
     * @return a redirect to the club's member management page
     */
    @PostMapping("/clubs/{clubID}/members/{memberID}/role")
    @Transactional
    public String presidentChangesRole(@PathVariable Long clubID, @PathVariable Long memberID,
            @RequestParam(required = false) String role, @AuthenticationPrincipal ClubHubPrincipal principal,
            RedirectAttributes redirectAttributes) {
        Club club = findClub(clubID);
        Student president = clubPermissions.studentOf(principal)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Only the club's President can change roles"));
        boolean isPresident = memberRepository.findByStudentAndClub(president, club)
                .map(membership -> membership.getRole() == ClubRole.PRESIDENT)
                .orElse(false);
        if (!isPresident) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the club's President can change roles");
        }
        Member member = memberRepository.findById(memberID)
                .filter(found -> found.getClub().getClubID().equals(clubID))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found in this club"));
        String membersPage = "redirect:/clubs/" + clubID + "/members";

        ClubRole newRole = parseRole(role);
        if (newRole == null || newRole == ClubRole.PRESIDENT) {
            redirectAttributes.addFlashAttribute("error",
                    "Choose Vice President, Treasurer, Secretary or Regular Member. To hand over the presidency, use My Clubs.");
            return membersPage;
        }
        if (member.getRole() == ClubRole.PRESIDENT) {
            redirectAttributes.addFlashAttribute("error", "The President's role can't be changed here.");
            return membersPage;
        }
        if (member.getRole() != newRole) {
            member.changeRole(newRole);
            memberRepository.save(member);
            notificationService.roleChanged(club, member);
        }
        redirectAttributes.addFlashAttribute("success", member.getStudent().getFirstName() + " "
                + member.getStudent().getLastName() + " is now " + newRole.getRole() + ".");
        return membersPage;
    }

    /**
     * Reads the role from the form. A missing or made-up role, e.g. role=OWNER, comes back as null.
     *
     * @param role the role's name from the form
     * @return the role, or null if it isn't one of the five
     */
    private static ClubRole parseRole(String role) {
        if (role == null) {
            return null;
        }
        try {
            return ClubRole.valueOf(role.trim());
        } catch (IllegalArgumentException notARole) {
            return null;
        }
    }

    /**
     * Finds one of the club's events, or answers 404 if it doesn't exist or belongs to another club.
     *
     * @param club    the club from the URL
     * @param eventID the event's ID from the URL
     * @return the event
     */
    private Event findEvent(Club club, Long eventID) {
        return eventRepository.findById(eventID)
                .filter(found -> found.getClub().getClubID().equals(club.getClubID()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    /**
     * The student IDs of everyone in the club, used to tell members and guests apart.
     *
     * @param club the club
     * @return the members' student IDs
     */
    private Set<Long> memberIds(Club club) {
        return memberRepository.findByClub(club).stream()
                .map(member -> member.getStudent().getId())
                .collect(Collectors.toSet());
    }

    /**
     * Sends the officer back to the attendance page with an error under the guest field and what they typed
     * still in it.
     *
     * @param message            what went wrong
     * @param studentNumber      the WSU ID they typed
     * @param redirectAttributes carries the message across the redirect
     * @param back               the redirect to the attendance page
     * @return the redirect
     */
    private String guestError(String message, String studentNumber, RedirectAttributes redirectAttributes,
            String back) {
        redirectAttributes.addFlashAttribute("guestError", message);
        redirectAttributes.addFlashAttribute("guestNumber", studentNumber);
        return back;
    }

    /**
     * Reads the month from the URL. A missing or made-up month falls back to this month rather than an error page,
     * since it only changes which month is on screen.
     *
     * @param month the month as yyyy-MM, or null
     * @return the month to show
     */
    private YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException notAMonth) {
            return YearMonth.now();
        }
    }

    /**
     * Lays out a month as weeks that start on Sunday, filling in days from the months either side so every
     * week has seven squares, and puts each event on its day.
     *
     * @param month  the month to show
     * @param events the club's events, earliest first
     * @param today  today's date, so the page can highlight it
     * @return the weeks, each a list of seven days
     */
    private List<List<CalendarDay>> calendarWeeks(YearMonth month, List<Event> events, LocalDate today) {
        Map<LocalDate, List<EventResponse>> byDay = new LinkedHashMap<>();
        for (Event event : events) {
            byDay.computeIfAbsent(event.getEventDate(), day -> new ArrayList<>()).add(EventResponse.from(event));
        }
        LocalDate first = month.atDay(1);
        LocalDate day = first.minusDays(first.getDayOfWeek().getValue() % 7);
        LocalDate last = month.atEndOfMonth();

        List<List<CalendarDay>> weeks = new ArrayList<>();
        while (!day.isAfter(last)) {
            List<CalendarDay> week = new ArrayList<>();
            for (int i = 0; i < DayOfWeek.values().length; i++) {
                week.add(new CalendarDay(day, YearMonth.from(day).equals(month), day.equals(today),
                        byDay.getOrDefault(day, List.of())));
                day = day.plusDays(1);
            }
            weeks.add(week);
        }
        return weeks;
    }
}
