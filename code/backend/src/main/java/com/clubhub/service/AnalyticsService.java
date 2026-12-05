package com.clubhub.service;

import com.clubhub.dto.AnalyticsResponse;
import com.clubhub.repository.AttendanceRepository;
import com.clubhub.repository.MemberRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final AttendanceRepository attendanceRepository;
    private final MemberRepository memberRepository;

    public AnalyticsService(
            AttendanceRepository attendanceRepository,
            MemberRepository memberRepository) {

        this.attendanceRepository = attendanceRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getClubAnalytics(Long clubID) {

        // 1. Count actual member attendance
        long memberAttendance =
                attendanceRepository.countAttendedByClub(clubID);

        // 2. Non-member attendance is not supported yet
        long nonMemberAttendance = 0;

        // 3. Calculate total attendance
        long totalAttendance =
                memberAttendance + nonMemberAttendance;

        // 4. Count club memberships
        long totalMembers =
                memberRepository.countMembersByClub(clubID);

        // 5. Check whether any relevant data exists
        long attendanceRecords =
                attendanceRepository.countRecordsByClub(clubID);

        String message = null;

        if (attendanceRecords == 0 || totalMembers == 0) {
            message = "Not enough data to display analytics";
        }

        // 6. Return analytics
        return new AnalyticsResponse(
                memberAttendance,
                nonMemberAttendance,
                totalAttendance,
                totalMembers,
                message
        );
    }
}