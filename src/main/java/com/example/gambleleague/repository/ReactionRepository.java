package com.example.gambleleague.repository;

import com.example.gambleleague.domain.Reaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReactionRepository extends JpaRepository<Reaction, Long> {

    List<Reaction> findByBetId(Long betId);

    Optional<Reaction> findByBetIdAndUserIdAndEmoji(Long betId, Long userId, String emoji);

    @Query("SELECT r.emoji, COUNT(r) FROM Reaction r WHERE r.bet.id = :betId GROUP BY r.emoji")
    List<Object[]> countReactionsByBetIdGroupedByEmoji(@Param("betId") Long betId);

    @Query("SELECT r.emoji FROM Reaction r WHERE r.bet.id = :betId AND r.user.id = :userId")
    List<String> findEmojisByBetIdAndUserId(@Param("betId") Long betId, @Param("userId") Long userId);

    @Query("SELECT r.emoji, r.user.username FROM Reaction r WHERE r.bet.id = :betId ORDER BY r.createdAt ASC")
    List<Object[]> findEmojisWithUsernamesByBetId(@Param("betId") Long betId);

    void deleteByBetIdAndUserIdAndEmoji(Long betId, Long userId, String emoji);
}
