package com.example.gambleleague.repository;

import com.example.gambleleague.domain.CommentReaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommentReactionRepository extends JpaRepository<CommentReaction, Long> {

    List<CommentReaction> findByCommentId(Long commentId);

    Optional<CommentReaction> findByCommentIdAndUserIdAndEmoji(Long commentId, Long userId, String emoji);

    @Query("SELECT r.emoji, COUNT(r) FROM CommentReaction r WHERE r.comment.id = :commentId GROUP BY r.emoji")
    List<Object[]> countReactionsByCommentIdGroupedByEmoji(@Param("commentId") Long commentId);

    @Query("SELECT r.emoji FROM CommentReaction r WHERE r.comment.id = :commentId AND r.user.id = :userId")
    List<String> findEmojisByCommentIdAndUserId(@Param("commentId") Long commentId, @Param("userId") Long userId);

    @Query("SELECT r.comment.id, r.emoji, COUNT(r) FROM CommentReaction r WHERE r.comment.id IN :commentIds GROUP BY r.comment.id, r.emoji")
    List<Object[]> countReactionsByCommentIdsGroupedByEmoji(@Param("commentIds") List<Long> commentIds);

    @Query("SELECT r.comment.id, r.emoji FROM CommentReaction r WHERE r.comment.id IN :commentIds AND r.user.id = :userId")
    List<Object[]> findEmojisByCommentIdsAndUserId(@Param("commentIds") List<Long> commentIds, @Param("userId") Long userId);

    @Query("SELECT r.emoji, r.user.username FROM CommentReaction r WHERE r.comment.id = :commentId ORDER BY r.createdAt ASC")
    List<Object[]> findEmojisWithUsernamesByCommentId(@Param("commentId") Long commentId);

    @Query("SELECT r.comment.id, r.emoji, r.user.username FROM CommentReaction r WHERE r.comment.id IN :commentIds ORDER BY r.createdAt ASC")
    List<Object[]> findEmojisWithUsernamesByCommentIds(@Param("commentIds") List<Long> commentIds);
}
