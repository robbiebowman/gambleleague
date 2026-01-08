package com.example.gambleleague.web;

import com.example.gambleleague.service.FeedService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bets/{betId}/comments")
public class CommentController {

    private final FeedService feedService;

    public CommentController(FeedService feedService) {
        this.feedService = feedService;
    }

    @GetMapping
    public ResponseEntity<List<FeedService.CommentDto>> getComments(
            @PathVariable("betId") Long betId,
            @RequestParam("requestingUserId") Long requestingUserId) {
        return ResponseEntity.ok(feedService.getComments(betId, requestingUserId));
    }

    @PostMapping
    public ResponseEntity<?> addComment(
            @PathVariable("betId") Long betId,
            @RequestBody AddCommentRequest request) {
        try {
            FeedService.CommentDto comment = feedService.addComment(betId, request.userId(), request.content());
            return ResponseEntity.status(HttpStatus.CREATED).body(comment);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<?> deleteComment(
            @PathVariable("betId") Long betId,
            @PathVariable("commentId") Long commentId,
            @RequestParam("userId") Long userId) {
        try {
            feedService.deleteComment(commentId, userId);
            return ResponseEntity.ok().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{commentId}/reactions")
    public ResponseEntity<List<FeedService.ReactionSummaryDto>> getCommentReactions(
            @PathVariable("betId") Long betId,
            @PathVariable("commentId") Long commentId) {
        return ResponseEntity.ok(feedService.getCommentReactions(commentId));
    }

    @PostMapping("/{commentId}/reactions/toggle")
    public ResponseEntity<?> toggleCommentReaction(
            @PathVariable("betId") Long betId,
            @PathVariable("commentId") Long commentId,
            @RequestBody ToggleReactionRequest request) {
        try {
            List<FeedService.ReactionSummaryDto> reactions = feedService.toggleCommentReaction(
                    commentId, request.userId(), request.emoji());
            return ResponseEntity.ok(reactions);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    public record AddCommentRequest(Long userId, String content) {}
    public record ToggleReactionRequest(Long userId, String emoji) {}
}
