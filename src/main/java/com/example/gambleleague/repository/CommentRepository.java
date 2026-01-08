package com.example.gambleleague.repository;

import com.example.gambleleague.domain.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByBetIdOrderByCreatedAtAsc(Long betId);

    @Query("SELECT COUNT(c) FROM Comment c WHERE c.bet.id = :betId")
    long countByBetId(@Param("betId") Long betId);

    void deleteByBetId(Long betId);
}
