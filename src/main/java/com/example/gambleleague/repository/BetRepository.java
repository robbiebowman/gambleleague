package com.example.gambleleague.repository;

import com.example.gambleleague.domain.Bet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BetRepository extends JpaRepository<Bet, Long> {
    List<Bet> findByLeagueIdOrderByCreatedAtDesc(Long leagueId);

    List<Bet> findByUserIdOrderByCreatedAtDesc(Long userId);
    
    @Query("SELECT b FROM Bet b WHERE b.league.id = :leagueId AND b.user.id = :userId ORDER BY b.createdAt DESC")
    List<Bet> findByLeagueIdAndUserIdOrderByCreatedAtDesc(@Param("leagueId") Long leagueId, @Param("userId") Long userId);
}

