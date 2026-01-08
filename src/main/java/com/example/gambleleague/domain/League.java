package com.example.gambleleague.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "leagues")
public class League {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 8)
    private String shareCode;

    @Column(nullable = false)
    private String name;

    @Column(length = 1500)
    private String description;

    @Column(nullable = false, length = 8)
    private String currency = "USD";

    @Column(name = "starting_bankroll", precision = 13, scale = 2, nullable = false)
    private BigDecimal startingBankroll = BigDecimal.valueOf(1000);

    @Column(length = 4000)
    private String rules;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @ManyToMany(mappedBy = "leagues", fetch = FetchType.LAZY)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private List<User> users = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_user_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User creator;

    public League() {
        this.shareCode = generateShareCode();
    }

    public League(String name, String description, String currency, BigDecimal startingBankroll, String rules, User creator) {
        this.shareCode = generateShareCode();
        this.name = name;
        this.description = description;
        if (currency != null) {
            this.currency = currency;
        }
        if (startingBankroll != null) {
            this.startingBankroll = startingBankroll;
        }
        this.rules = rules;
        this.creator = creator;
    }

    private static String generateShareCode() {
        // Generate an 8-character alphanumeric code
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    public String getShareCode() {
        return shareCode;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getStartingBankroll() {
        return startingBankroll;
    }

    public void setStartingBankroll(BigDecimal startingBankroll) {
        this.startingBankroll = startingBankroll;
    }

    public String getRules() {
        return rules;
    }

    public void setRules(String rules) {
        this.rules = rules;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<User> getUsers() {
        return users;
    }

    public User getCreator() {
        return creator;
    }

    public void setCreator(User creator) {
        this.creator = creator;
    }
}

