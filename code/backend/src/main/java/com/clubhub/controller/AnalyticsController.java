package com.clubhub.controller;

import com.clubhub.dto.AnalyticsResponse;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.MemberRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.service.AnalyticsService;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ClubRepository clubRepository;
    private final StudentRepository studentRepository;
    private final MemberRepository memberRepository;

    public AnalyticsController(
            AnalyticsService analyticsService,
            ClubRepository clubRepository,
            StudentRepository studentRepository,
            MemberRepository memberRepository) {

        this.analyticsService = analyticsService;
        this.clubRepository = clubRepository;
        this.studentRepository = studentRepository;
        this.memberRepository = memberRepository;
    }

    @GetMapping("/clubs/{clubID}/analytics")
    public ResponseEntity<AnalyticsResponse> getClubAnalytics(
            @PathVariable Long clubID,
            @AuthenticationPrincipal StudentPrincipal principal) {

        // 1. Find the signed-in student
        Student student = studentRepository.findById(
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
        Optional<Member> membership =
                memberRepository.findByStudentAndClub(student, club);

        if (membership.isEmpty()
                || membership.get().getRole() == ClubRole.REGULARMEMBER) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only club officers can view analytics"
            );
        }

        // 4. Retrieve analytics
        AnalyticsResponse response =
                analyticsService.getClubAnalytics(clubID);

        return ResponseEntity.ok(response);
    }
}