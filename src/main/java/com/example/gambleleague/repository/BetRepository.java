package com.example.gambleleague.repository;

import com.example.gambleleague.domain.Bet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BetRepository extends JpaRepository<Bet, Long> {
    List<Bet> findByLeagueIdOrderByCreatedAtDesc(Long leagueId);

    List<Bet> findByUserIdOrderByCreatedAtDesc(Long userId);
}

