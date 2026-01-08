package com.example.gambleleague.service;

import com.example.gambleleague.domain.*;
import com.example.gambleleague.repository.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class FeedService {

    private final BetRepository betRepository;
    private final CommentRepository commentRepository;
    private final ReactionRepository reactionRepository;
    private final CommentReactionRepository commentReactionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public FeedService(BetRepository betRepository,
                       CommentRepository commentRepository,
                       ReactionRepository reactionRepository,
                       CommentReactionRepository commentReactionRepository,
                       UserRepository userRepository,
                       NotificationService notificationService) {
        this.betRepository = betRepository;
        this.commentRepository = commentRepository;
        this.reactionRepository = reactionRepository;
        this.commentReactionRepository = commentReactionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // DTO records for API responses
    public record FeedItemDto(
            Long betId,
            String event,
            String market,
            BigDecimal odds,
            BigDecimal stake,
            String status,
            String createdAt,
            Long userId,
            String userName,
            Long leagueId,
            String leagueName,
            String leagueCurrency,
            boolean isRedacted,
            int commentCount,
            List<ReactionSummaryDto> reactions,
            List<String> currentUserReactions
    ) {}

    public record ReactionSummaryDto(String emoji, long count, List<String> userNames) {}

    public record CommentDto(
            Long id,
            String content,
            String createdAt,
            Long userId,
            String userName,
            boolean canDelete,
            List<ReactionSummaryDto> reactions,
            List<String> currentUserReactions
    ) {}

    @Transactional(readOnly = true)
    public Page<FeedItemDto> getFeed(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size);

        // 1. Fetch paginated bets from all user's leagues
        Page<Bet> betPage = betRepository.findFeedBetsForUser(userId, pageRequest);

        if (betPage.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageRequest, 0);
        }

        // 2. Get bet IDs and batch fetch with user/league
        List<Long> betIds = betPage.getContent().stream()
                .map(Bet::getId)
                .toList();

        List<Bet> betsWithDetails = betRepository.findByIdInWithUserAndLeague(betIds);

        // Maintain original order
        Map<Long, Bet> betMap = betsWithDetails.stream()
                .collect(Collectors.toMap(Bet::getId, b -> b));

        // 3. Batch fetch comment counts
        Map<Long, Long> commentCounts = new HashMap<>();
        for (Long betId : betIds) {
            commentCounts.put(betId, commentRepository.countByBetId(betId));
        }

        // 4. Batch fetch reactions with usernames for each bet
        Map<Long, List<ReactionSummaryDto>> reactionsByBet = new HashMap<>();
        Map<Long, List<String>> userReactionsByBet = new HashMap<>();

        for (Long betId : betIds) {
            List<Object[]> emojiUserPairs = reactionRepository.findEmojisWithUsernamesByBetId(betId);
            reactionsByBet.put(betId, buildReactionSummaries(emojiUserPairs));

            List<String> userReactions = reactionRepository.findEmojisByBetIdAndUserId(betId, userId);
            userReactionsByBet.put(betId, userReactions);
        }

        // 5. Build DTOs (no redaction - all bets visible)
        List<FeedItemDto> feedItems = betIds.stream()
                .map(betId -> {
                    Bet bet = betMap.get(betId);
                    if (bet == null) return null;

                    return new FeedItemDto(
                            bet.getId(),
                            bet.getEvent(),
                            bet.getMarket(),
                            bet.getOdds(),
                            bet.getStake(),
                            bet.getStatus().name(),
                            bet.getCreatedAt() != null ? bet.getCreatedAt().toString() : null,
                            bet.getUser().getId(),
                            bet.getUser().getUsername(),
                            bet.getLeague().getId(),
                            bet.getLeague().getName(),
                            bet.getLeague().getCurrency(),
                            false,
                            commentCounts.getOrDefault(betId, 0L).intValue(),
                            reactionsByBet.getOrDefault(betId, Collections.emptyList()),
                            userReactionsByBet.getOrDefault(betId, Collections.emptyList())
                    );
                })
                .filter(Objects::nonNull)
                .toList();

        return new PageImpl<>(feedItems, pageRequest, betPage.getTotalElements());
    }

    // ==================== COMMENTS ====================

    public CommentDto addComment(Long betId, Long userId, String content) {
        Bet bet = betRepository.findById(betId)
                .orElseThrow(() -> new EntityNotFoundException("Bet %d not found".formatted(betId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        // Validate: user must be member of the bet's league
        boolean isMember = bet.getLeague().getUsers().stream()
                .anyMatch(u -> u.getId().equals(userId));
        if (!isMember) {
            throw new IllegalStateException("User %d is not a member of the league".formatted(userId));
        }

        // Validate content
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content cannot be empty");
        }
        if (content.length() > 1000) {
            throw new IllegalArgumentException("Comment content cannot exceed 1000 characters");
        }

        Comment comment = new Comment(content.trim(), bet, user);
        comment = commentRepository.save(comment);

        // Notify bet owner
        notificationService.notifyBetOwner(
                bet,
                user,
                "COMMENT_ON_BET",
                "%s commented on your bet".formatted(user.getUsername())
        );

        // Notify other commenters on this bet
        notificationService.notifyOtherCommenters(
                bet,
                user,
                "COMMENT_ON_THREAD",
                "%s also commented on a bet you commented on".formatted(user.getUsername()),
                comment.getId()
        );

        return new CommentDto(
                comment.getId(),
                comment.getContent(),
                comment.getCreatedAt().toString(),
                user.getId(),
                user.getUsername(),
                true, // creator can always delete
                Collections.emptyList(),
                Collections.emptyList()
        );
    }

    public void deleteComment(Long commentId, Long userId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment %d not found".formatted(commentId)));

        // Validate: user must own the comment
        if (!comment.getUser().getId().equals(userId)) {
            throw new IllegalStateException("User %d cannot delete this comment".formatted(userId));
        }

        commentRepository.delete(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentDto> getComments(Long betId, Long requestingUserId) {
        List<Comment> comments = commentRepository.findByBetIdOrderByCreatedAtAsc(betId);

        if (comments.isEmpty()) {
            return Collections.emptyList();
        }

        // Batch fetch comment IDs
        List<Long> commentIds = comments.stream().map(Comment::getId).toList();

        // Batch fetch reactions with usernames for each comment
        Map<Long, List<ReactionSummaryDto>> reactionsByComment = new HashMap<>();
        List<Object[]> allReactions = commentReactionRepository.findEmojisWithUsernamesByCommentIds(commentIds);
        // Group by commentId, then by emoji
        Map<Long, Map<String, List<String>>> commentEmojiUsers = new HashMap<>();
        for (Object[] row : allReactions) {
            Long commentId = (Long) row[0];
            String emoji = (String) row[1];
            String username = (String) row[2];
            commentEmojiUsers.computeIfAbsent(commentId, k -> new LinkedHashMap<>())
                    .computeIfAbsent(emoji, k -> new ArrayList<>())
                    .add(username);
        }
        for (Map.Entry<Long, Map<String, List<String>>> entry : commentEmojiUsers.entrySet()) {
            List<ReactionSummaryDto> reactions = entry.getValue().entrySet().stream()
                    .map(e -> new ReactionSummaryDto(e.getKey(), e.getValue().size(), e.getValue()))
                    .toList();
            reactionsByComment.put(entry.getKey(), reactions);
        }

        // Batch fetch user's reactions for these comments
        Map<Long, List<String>> userReactionsByComment = new HashMap<>();
        List<Object[]> userReactions = commentReactionRepository.findEmojisByCommentIdsAndUserId(commentIds, requestingUserId);
        for (Object[] row : userReactions) {
            Long commentId = (Long) row[0];
            String emoji = (String) row[1];
            userReactionsByComment.computeIfAbsent(commentId, k -> new ArrayList<>()).add(emoji);
        }

        return comments.stream()
                .map(c -> new CommentDto(
                        c.getId(),
                        c.getContent(),
                        c.getCreatedAt().toString(),
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getId().equals(requestingUserId),
                        reactionsByComment.getOrDefault(c.getId(), Collections.emptyList()),
                        userReactionsByComment.getOrDefault(c.getId(), Collections.emptyList())
                ))
                .toList();
    }

    // ==================== REACTIONS ====================

    public List<ReactionSummaryDto> toggleReaction(Long betId, Long userId, String emoji) {
        Bet bet = betRepository.findById(betId)
                .orElseThrow(() -> new EntityNotFoundException("Bet %d not found".formatted(betId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        // Validate: user must be member of the bet's league
        boolean isMember = bet.getLeague().getUsers().stream()
                .anyMatch(u -> u.getId().equals(userId));
        if (!isMember) {
            throw new IllegalStateException("User %d is not a member of the league".formatted(userId));
        }

        // Validate emoji
        if (emoji == null || emoji.trim().isEmpty()) {
            throw new IllegalArgumentException("Emoji cannot be empty");
        }
        if (emoji.length() > 32) {
            throw new IllegalArgumentException("Emoji too long");
        }

        // Check if reaction already exists
        Optional<Reaction> existing = reactionRepository.findByBetIdAndUserIdAndEmoji(betId, userId, emoji);

        if (existing.isPresent()) {
            // Remove the reaction
            reactionRepository.delete(existing.get());
        } else {
            // Add the reaction
            Reaction reaction = new Reaction(emoji, bet, user);
            reactionRepository.save(reaction);

            // Notify bet owner
            notificationService.notifyBetOwner(
                    bet,
                    user,
                    "REACTION_ON_BET",
                    "%s reacted %s to your bet".formatted(user.getUsername(), emoji)
            );
        }

        // Return updated reaction counts
        return getReactions(betId);
    }

    @Transactional(readOnly = true)
    public List<ReactionSummaryDto> getReactions(Long betId) {
        List<Object[]> emojiUserPairs = reactionRepository.findEmojisWithUsernamesByBetId(betId);
        return buildReactionSummaries(emojiUserPairs);
    }

    @Transactional(readOnly = true)
    public List<String> getUserReactionsForBet(Long betId, Long userId) {
        return reactionRepository.findEmojisByBetIdAndUserId(betId, userId);
    }

    // ==================== COMMENT REACTIONS ====================

    public List<ReactionSummaryDto> toggleCommentReaction(Long commentId, Long userId, String emoji) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("Comment %d not found".formatted(commentId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        // Validate: user must be member of the comment's bet's league
        boolean isMember = comment.getBet().getLeague().getUsers().stream()
                .anyMatch(u -> u.getId().equals(userId));
        if (!isMember) {
            throw new IllegalStateException("User %d is not a member of the league".formatted(userId));
        }

        // Validate emoji
        if (emoji == null || emoji.trim().isEmpty()) {
            throw new IllegalArgumentException("Emoji cannot be empty");
        }
        if (emoji.length() > 32) {
            throw new IllegalArgumentException("Emoji too long");
        }

        // Check if reaction already exists
        Optional<CommentReaction> existing = commentReactionRepository.findByCommentIdAndUserIdAndEmoji(commentId, userId, emoji);

        if (existing.isPresent()) {
            // Remove the reaction
            commentReactionRepository.delete(existing.get());
        } else {
            // Add the reaction
            CommentReaction reaction = new CommentReaction(emoji, comment, user);
            commentReactionRepository.save(reaction);

            // Notify comment owner
            notificationService.notifyCommentOwner(
                    comment,
                    user,
                    "REACTION_ON_COMMENT",
                    "%s reacted %s to your comment".formatted(user.getUsername(), emoji)
            );
        }

        // Return updated reaction counts
        return getCommentReactions(commentId);
    }

    @Transactional(readOnly = true)
    public List<ReactionSummaryDto> getCommentReactions(Long commentId) {
        List<Object[]> emojiUserPairs = commentReactionRepository.findEmojisWithUsernamesByCommentId(commentId);
        return buildReactionSummaries(emojiUserPairs);
    }

    @Transactional(readOnly = true)
    public List<String> getUserReactionsForComment(Long commentId, Long userId) {
        return commentReactionRepository.findEmojisByCommentIdAndUserId(commentId, userId);
    }

    // Helper method to build ReactionSummaryDto list from emoji-username pairs
    private List<ReactionSummaryDto> buildReactionSummaries(List<Object[]> emojiUserPairs) {
        // Group by emoji, preserving order
        Map<String, List<String>> emojiUsers = new LinkedHashMap<>();
        for (Object[] row : emojiUserPairs) {
            String emoji = (String) row[0];
            String username = (String) row[1];
            emojiUsers.computeIfAbsent(emoji, k -> new ArrayList<>()).add(username);
        }
        return emojiUsers.entrySet().stream()
                .map(e -> new ReactionSummaryDto(e.getKey(), e.getValue().size(), e.getValue()))
                .toList();
    }
}
