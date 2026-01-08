package com.example.gambleleague.service;

import com.example.gambleleague.domain.*;
import com.example.gambleleague.repository.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final BetRepository betRepository;
    private final CommentRepository commentRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository,
                               BetRepository betRepository,
                               CommentRepository commentRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.betRepository = betRepository;
        this.commentRepository = commentRepository;
    }

    // DTO for API responses
    public record NotificationDto(
            Long id,
            String type,
            String message,
            String createdAt,
            Long actorUserId,
            String actorUserName,
            Long betId,
            Long commentId,
            boolean read
    ) {}

    @Transactional(readOnly = true)
    public Page<NotificationDto> getNotifications(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size);
        Page<Notification> notificationPage = notificationRepository.findByUserId(userId, pageRequest);

        if (notificationPage.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageRequest, 0);
        }

        List<Long> notificationIds = notificationPage.getContent().stream()
                .map(Notification::getId)
                .toList();

        List<Notification> notificationsWithDetails = notificationRepository.findByIdInWithActorUser(notificationIds);

        // Maintain original order
        Map<Long, Notification> notificationMap = notificationsWithDetails.stream()
                .collect(Collectors.toMap(Notification::getId, n -> n));

        List<NotificationDto> dtos = notificationIds.stream()
                .map(id -> {
                    Notification n = notificationMap.get(id);
                    if (n == null) return null;
                    return new NotificationDto(
                            n.getId(),
                            n.getType(),
                            n.getMessage(),
                            n.getCreatedAt() != null ? n.getCreatedAt().toString() : null,
                            n.getActorUser().getId(),
                            n.getActorUser().getUsername(),
                            n.getBet() != null ? n.getBet().getId() : null,
                            n.getComment() != null ? n.getComment().getId() : null,
                            n.isRead()
                    );
                })
                .filter(Objects::nonNull)
                .toList();

        return new PageImpl<>(dtos, pageRequest, notificationPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countUnreadByUserId(userId);
    }

    public void markAllAsRead(Long userId) {
        notificationRepository.markAllAsReadByUserId(userId);
    }

    public void createNotification(Long userId, Long actorUserId, String type, String message, Long betId, Long commentId) {
        // Don't notify yourself
        if (userId.equals(actorUserId)) {
            return;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));
        User actorUser = userRepository.findById(actorUserId)
                .orElseThrow(() -> new EntityNotFoundException("Actor user %d not found".formatted(actorUserId)));

        Bet bet = null;
        if (betId != null) {
            bet = betRepository.findById(betId).orElse(null);
        }

        Comment comment = null;
        if (commentId != null) {
            comment = commentRepository.findById(commentId).orElse(null);
        }

        Notification notification = new Notification(type, message, user, actorUser, bet, comment);
        notificationRepository.save(notification);
    }

    // Helper method to notify bet owner
    public void notifyBetOwner(Bet bet, User actor, String type, String message) {
        createNotification(
                bet.getUser().getId(),
                actor.getId(),
                type,
                message,
                bet.getId(),
                null
        );
    }

    // Helper method to notify comment owner
    public void notifyCommentOwner(Comment comment, User actor, String type, String message) {
        createNotification(
                comment.getUser().getId(),
                actor.getId(),
                type,
                message,
                comment.getBet().getId(),
                comment.getId()
        );
    }

    // Helper method to notify other commenters on a bet
    public void notifyOtherCommenters(Bet bet, User actor, String type, String message, Long excludeCommentId) {
        List<Comment> comments = commentRepository.findByBetIdOrderByCreatedAtAsc(bet.getId());

        Set<Long> notifiedUserIds = new HashSet<>();
        notifiedUserIds.add(actor.getId()); // Don't notify the actor
        notifiedUserIds.add(bet.getUser().getId()); // Bet owner is notified separately

        for (Comment comment : comments) {
            Long commentUserId = comment.getUser().getId();
            if (!notifiedUserIds.contains(commentUserId)) {
                createNotification(
                        commentUserId,
                        actor.getId(),
                        type,
                        message,
                        bet.getId(),
                        excludeCommentId
                );
                notifiedUserIds.add(commentUserId);
            }
        }
    }
}
