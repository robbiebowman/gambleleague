package com.example.gambleleague.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "comment_reactions", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"comment_id", "user_id", "emoji"})
})
public class CommentReaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String emoji;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", nullable = false)
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public CommentReaction() {}

    public CommentReaction(String emoji, Comment comment, User user) {
        this.emoji = emoji;
        this.comment = comment;
        this.user = user;
    }

    public Long getId() { return id; }
    public String getEmoji() { return emoji; }
    public Instant getCreatedAt() { return createdAt; }
    public Comment getComment() { return comment; }
    public User getUser() { return user; }
}
