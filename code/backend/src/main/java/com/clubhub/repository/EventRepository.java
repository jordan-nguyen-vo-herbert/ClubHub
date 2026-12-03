package com.clubhub.repository;

import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {
    // Restored for AdminController club deletion
    List<Event> findByClub(Club club);

    List<Event> findByClubOrderByEventDateAscEventTimeAsc(Club club);
}
