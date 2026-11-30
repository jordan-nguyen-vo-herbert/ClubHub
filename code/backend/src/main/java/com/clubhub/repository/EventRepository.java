package com.clubhub.repository;

import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {
    // A club's events, so deleting the club can delete them and their attendance first (FR-009-10)
    List<Event> findByClub(Club club);
}
