package com.clubhub.repository;

import com.clubhub.entities.MembershipRequest;
import com.clubhub.entities.Club;
import com.clubhub.entities.Student;
import com.clubhub.entities.RequestStatus;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;

public interface MembershipRequestRepository
        extends CrudRepository<MembershipRequest, Long> {

    List<MembershipRequest> findByClubAndStatus(
        Club club, RequestStatus status);

    Optional<MembershipRequest> findByStudentAndClubAndStatus(
        Student student, Club club, RequestStatus status);

    // A student's requests with one status, newest first, for the My clubs page
    List<MembershipRequest> findByStudentAndStatusOrderByRequestDateDesc(
        Student student, RequestStatus status);

    // Deleting a club deletes its join requests first, whatever their status (FR-009-10)
    // Spring writes the delete from the method name, the caller runs it in a transaction
    void deleteByClub(Club club);
}