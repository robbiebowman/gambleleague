package com.example.gambleleague.web;

import com.example.gambleleague.service.FeedService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bets/{betId}/reactions")
public class ReactionController {

    private final FeedService feedService;

    public ReactionController(FeedService feedService) {
        this.feedService = feedService;
    }

    @GetMapping
    public ResponseEntity<List<FeedService.ReactionSummaryDto>> getReactions(@PathVariable("betId") Long betId) {
        return ResponseEntity.ok(feedService.getReactions(betId));
    }

    @PostMapping("/toggle")
    public ResponseEntity<?> toggleReaction(
            @PathVariable("betId") Long betId,
            @RequestBody ToggleReactionRequest request) {
        try {
            List<FeedService.ReactionSummaryDto> reactions = feedService.toggleReaction(
                    betId, request.userId(), request.emoji());
            return ResponseEntity.ok(reactions);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<String>> getUserReactions(
            @PathVariable("betId") Long betId,
            @PathVariable("userId") Long userId) {
        return ResponseEntity.ok(feedService.getUserReactionsForBet(betId, userId));
    }

    public record ToggleReactionRequest(Long userId, String emoji) {}
}
