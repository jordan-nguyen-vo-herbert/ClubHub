package com.clubhub.repository;

import com.clubhub.entities.Club;
import com.clubhub.entities.Event;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.clubhub.entities.Club;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;


public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByClubOrderByEventDateAscEventTimeAsc(Club club);
}
