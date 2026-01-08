package com.example.gambleleague.repository;

import com.example.gambleleague.domain.Bet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BetRepository extends JpaRepository<Bet, Long> {
    List<Bet> findByLeagueIdOrderByCreatedAtDesc(Long leagueId);

    List<Bet> findByUserIdOrderByCreatedAtDesc(Long userId);
    
    @Query("SELECT b FROM Bet b WHERE b.league.id = :leagueId AND b.user.id = :userId ORDER BY b.createdAt DESC")
    List<Bet> findByLeagueIdAndUserIdOrderByCreatedAtDesc(@Param("leagueId") Long leagueId, @Param("userId") Long userId);

    @Query("""
        SELECT b FROM Bet b
        JOIN b.league l
        JOIN l.users u
        WHERE u.id = :userId
        ORDER BY b.createdAt DESC
        """)
    Page<Bet> findFeedBetsForUser(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT b FROM Bet b JOIN FETCH b.user JOIN FETCH b.league WHERE b.id IN :betIds")
    List<Bet> findByIdInWithUserAndLeague(@Param("betIds") List<Long> betIds);
}

