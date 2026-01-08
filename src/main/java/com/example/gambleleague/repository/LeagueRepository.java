package com.example.gambleleague.repository;

import com.example.gambleleague.domain.League;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeagueRepository extends JpaRepository<League, Long> {

    @EntityGraph(attributePaths = {"users", "creator"})
    List<League> findAll();

    @EntityGraph(attributePaths = {"users", "creator"})
    Optional<League> findById(Long id);

    @EntityGraph(attributePaths = {"users", "creator"})
    Optional<League> findByShareCode(String shareCode);
}

