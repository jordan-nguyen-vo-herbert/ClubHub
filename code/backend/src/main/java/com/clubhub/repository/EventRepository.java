package com.clubhub.repository;

import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {
    // A club's events, so deleting the club can delete them and their attendance first
    List<Event> findByClub(Club club);

    List<Event> findByClubOrderByEventDateAscEventTimeAsc(Club club);

    // A club's next three events on or after a date, soonest first, for the My Clubs tiles (FR-011-04)
    // Spring Data builds the query from the name: Top3 = LIMIT 3, GreaterThanEqual = eventDate >= from
    List<Event> findTop3ByClubAndEventDateGreaterThanEqualOrderByEventDateAscEventTimeAsc(Club club, LocalDate from);
}
