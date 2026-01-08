package com.example.gambleleague.service;

import com.example.gambleleague.domain.Bet;
import com.example.gambleleague.domain.BetStatus;
import com.example.gambleleague.domain.League;
import com.example.gambleleague.domain.User;
import com.example.gambleleague.repository.BetRepository;
import com.example.gambleleague.repository.LeagueRepository;
import com.example.gambleleague.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class LeagueService {

    private final LeagueRepository leagueRepository;
    private final BetRepository betRepository;
    private final UserRepository userRepository;

    public LeagueService(LeagueRepository leagueRepository,
                         BetRepository betRepository,
                         UserRepository userRepository) {
        this.leagueRepository = leagueRepository;
        this.betRepository = betRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<League> getLeagues() {
        return leagueRepository.findAll();
    }

    @Transactional(readOnly = true)
    public League getLeague(Long id) {
        return leagueRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("League %d not found".formatted(id)));
    }

    public League createLeague(String name, String description, String currency, 
                              BigDecimal startingBankroll, String rules, Long creatorUserId) {
        User creator = userRepository.findById(creatorUserId)
                .orElseThrow(() -> new EntityNotFoundException("Creator user %d not found".formatted(creatorUserId)));

        // Stub: check if user has enough coins (always returns true for now)
        if (!creator.hasEnoughCoins(startingBankroll)) {
            throw new IllegalStateException("User %d does not have enough coins to create a league".formatted(creator.getId()));
        }

        League league = new League(
                name,
                description,
                currency,
                startingBankroll,
                rules,
                creator
        );
        League saved = leagueRepository.save(league);
        
        // Auto-add creator as a member of the league
        saved.getUsers().add(creator);
        creator.getLeagues().add(saved);
        
        return saved;
    }

    public void addUserToLeague(Long leagueId, Long userId) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new EntityNotFoundException("League %d not found".formatted(leagueId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        if (league.getUsers().contains(user)) {
            throw new IllegalStateException("User %d already joined league %d".formatted(userId, leagueId));
        }

        league.getUsers().add(user);
        user.getLeagues().add(league);
    }

    public League joinLeagueByShareCode(String shareCode, Long userId) {
        League league = leagueRepository.findByShareCode(shareCode.toUpperCase())
                .orElseThrow(() -> new EntityNotFoundException("League with share code '%s' not found".formatted(shareCode)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        boolean alreadyMember = league.getUsers().stream()
                .anyMatch(u -> u.getId().equals(user.getId()));
        if (alreadyMember) {
            throw new IllegalStateException("You are already a member of this league");
        }

        league.getUsers().add(user);
        user.getLeagues().add(league);
        
        return league;
    }

    public void leaveLeague(Long leagueId, Long userId) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new EntityNotFoundException("League %d not found".formatted(leagueId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        // Can't leave if you're the creator
        if (league.getCreator().getId().equals(userId)) {
            throw new IllegalStateException("League creator cannot leave the league");
        }

        // Remove from both sides of the relationship
        league.getUsers().removeIf(u -> u.getId().equals(userId));
        user.getLeagues().removeIf(l -> l.getId().equals(leagueId));
    }

    public Bet addBet(Long leagueId, Long userId, String event, String market,
                     BigDecimal odds, BigDecimal stake, LocalDate settlementDate, String notes) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new EntityNotFoundException("League %d not found".formatted(leagueId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        if (!league.getUsers().contains(user)) {
            throw new IllegalStateException("User %d is not a member of league %d".formatted(userId, leagueId));
        }

        // ═══════════════════════════════════════════════════════════════════
        // INPUT VALIDATION
        // ═══════════════════════════════════════════════════════════════════
        
        // Validate stake is positive
        if (stake == null || stake.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Stake must be greater than zero");
        }
        
        // Validate odds are >= 1.0 (decimal odds)
        if (odds == null || odds.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("Odds must be at least 1.0");
        }
        
        // Validate event is not empty
        if (event == null || event.trim().isEmpty()) {
            throw new IllegalArgumentException("Event name is required");
        }
        
        // Validate settlement date is at least tomorrow (if provided)
        if (settlementDate != null && !settlementDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Settlement date must be at least tomorrow");
        }

        // ═══════════════════════════════════════════════════════════════════
        // BANKROLL PROTECTION
        // ═══════════════════════════════════════════════════════════════════
        
        // Calculate current open exposure (pending bets) for this user in this league
        BigDecimal currentOpenExposure = betRepository.findByLeagueIdAndUserIdOrderByCreatedAtDesc(leagueId, userId)
                .stream()
                .filter(b -> b.getStatus() == BetStatus.PENDING)
                .map(Bet::getStake)
                .map(this::safe)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // Calculate available bankroll
        BigDecimal startingBankroll = safe(league.getStartingBankroll());
        BigDecimal settledProfit = calculateUserSettledProfit(leagueId, userId);
        BigDecimal availableBankroll = startingBankroll.add(settledProfit).subtract(currentOpenExposure);
        
        // Check if new bet would exceed available bankroll
        if (stake.compareTo(availableBankroll) > 0) {
            throw new IllegalStateException(
                    "Insufficient bankroll. Available: $%s, Requested stake: $%s"
                            .formatted(availableBankroll.setScale(2, RoundingMode.HALF_UP), 
                                       stake.setScale(2, RoundingMode.HALF_UP)));
        }

        Bet bet = new Bet(
                event,
                market,
                odds,
                stake,
                settlementDate,
                BetStatus.PENDING,
                notes
        );
        bet.setLeague(league);
        bet.setUser(user);

        return betRepository.save(bet);
    }
    
    /**
     * Calculate total settled profit for a user in a league
     */
    private BigDecimal calculateUserSettledProfit(Long leagueId, Long userId) {
        return betRepository.findByLeagueIdAndUserIdOrderByCreatedAtDesc(leagueId, userId)
                .stream()
                .filter(b -> b.getStatus() != BetStatus.PENDING)
                .map(this::calculateBetProfit)
                .filter(Objects::nonNull)
                .map(this::safe)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Bet settleBet(Long betId, BetStatus status, BigDecimal resultProfitOverride) {
        Bet bet = betRepository.findById(betId)
                .orElseThrow(() -> new EntityNotFoundException("Bet %d not found".formatted(betId)));

        bet.setStatus(status);

        if (status == BetStatus.PENDING) {
            bet.setResultProfitOverride(null);
            bet.setSettledAt(null);
        } else {
            bet.setResultProfitOverride(resultProfitOverride);
            bet.setSettledAt(Instant.now());
        }

        return betRepository.save(bet);
    }

    public record StandingsRow(
            Long userId,
            String userName,
            BigDecimal settledProfit,
            BigDecimal pendingStakes,
            BigDecimal currentBankroll,
            BigDecimal potentialBalance
    ) {}

    public List<StandingsRow> computeStandings(League league) {
        return computeStandings(league, Instant.now());
    }

    private List<StandingsRow> computeStandings(League league, Instant asOf) {
        BigDecimal leagueStarting = safe(league.getStartingBankroll());

        // Query bets directly from repository to ensure we get all bets, including newly saved ones
        List<Bet> leagueBets = betRepository.findByLeagueIdOrderByCreatedAtDesc(league.getId()).stream()
                .filter(bet -> occurredOnOrBefore(bet.getCreatedAt(), asOf))
                .toList();

        return league.getUsers().stream()
                .map(user -> {
                    // Filter bets for this user in this league
                    List<Bet> userBets = leagueBets.stream()
                            .filter(bet -> bet.getUser().getId().equals(user.getId()))
                            .toList();

                    BigDecimal settledProfit = userBets.stream()
                            .filter(bet -> isSettledAsOf(bet, asOf))
                            .map(this::calculateBetProfit)
                            .filter(Objects::nonNull)
                            .map(this::safe)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    // Pending stakes = sum of all pending bet stakes
                    List<Bet> pendingBets = userBets.stream()
                            .filter(bet -> !isSettledAsOf(bet, asOf))
                            .toList();

                    BigDecimal pendingStakes = pendingBets.stream()
                            .map(Bet::getStake)
                            .map(this::safe)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal currentBankroll = leagueStarting.add(settledProfit).subtract(pendingStakes);

                    // Potential balance = what they'd have if all pending bets won
                    // If a bet wins, they get stake * odds back
                    BigDecimal potentialWinnings = pendingBets.stream()
                            .map(bet -> safe(bet.getStake()).multiply(safe(bet.getOdds())))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal potentialBalance = currentBankroll.add(potentialWinnings);

                    return new StandingsRow(
                            user.getId(),
                            user.getUsername(),
                            settledProfit,
                            pendingStakes,
                            currentBankroll,
                            potentialBalance
                    );
                })
                .sorted(Comparator.comparing(StandingsRow::currentBankroll).reversed())
                .toList();
    }

    private boolean isSettledAsOf(Bet bet, Instant asOf) {
        BetStatus status = bet.getStatus();
        if (status == null || status == BetStatus.PENDING) {
            return false;
        }
        Instant settledAt = bet.getSettledAt();
        return settledAt == null || !settledAt.isAfter(asOf);
    }

    private boolean occurredOnOrBefore(Instant timestamp, Instant asOf) {
        return timestamp == null || !timestamp.isAfter(asOf);
    }

    private BigDecimal calculateBetProfit(Bet bet) {
        BetStatus status = bet.getStatus();
        if (status == null || status == BetStatus.PENDING) {
            return null;
        }
        BigDecimal override = bet.getResultProfitOverride();
        if (override != null) {
            return override;
        }
        return defaultSettlement(bet.getStake(), bet.getOdds(), status);
    }

    private BigDecimal defaultSettlement(BigDecimal stake, BigDecimal odds, BetStatus status) {
        return switch (status) {
            case WON -> safe(stake).multiply(safe(odds).subtract(BigDecimal.ONE));
            case LOST -> safe(stake).negate();
            case VOID -> BigDecimal.ZERO;
            case PENDING -> null;
        };
    }

private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
