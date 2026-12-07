package com.clubhub.repository;

import com.clubhub.entities.Member;
import com.clubhub.entities.Club;
import com.clubhub.entities.Student;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends CrudRepository<Member, Long> {
    // Find a student's membership in a particular club
    Optional<Member> findByStudentAndClub(Student student, Club club);
    // Retrieve all members of a particular club
    List<Member> findByClub(Club club);

    // Every club a student belongs to, for the My clubs page (/clubs/joined) and My Clubs (/my-clubs, FR-011-01)
    List<Member> findByStudent(Student student);
    // Count memberships belonging to a club
    @Query("""
        SELECT COUNT(m)
        FROM Member m
        WHERE m.club.clubID = :clubID
        """)
    long countMembersByClub(@Param("clubID") Long clubID);
}