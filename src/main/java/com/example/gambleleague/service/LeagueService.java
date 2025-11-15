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
        return leagueRepository.save(league);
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

    public Bet addBet(Long leagueId, Long userId, String event, String market,
                     BigDecimal odds, BigDecimal stake, LocalDate settlementDate, String notes) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new EntityNotFoundException("League %d not found".formatted(leagueId)));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User %d not found".formatted(userId)));

        if (!league.getUsers().contains(user)) {
            throw new IllegalStateException("User %d is not a member of league %d".formatted(userId, leagueId));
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
            BigDecimal openExposure,
            BigDecimal currentBankroll,
            BigDecimal totalStaked,
            double roi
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

                    BigDecimal openExposure = userBets.stream()
                            .filter(bet -> !isSettledAsOf(bet, asOf))
                            .map(Bet::getStake)
                            .map(this::safe)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal totalStaked = userBets.stream()
                            .map(Bet::getStake)
                            .map(this::safe)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal currentBankroll = leagueStarting.add(settledProfit).subtract(openExposure);

                    double roi = BigDecimal.ZERO.compareTo(totalStaked) == 0
                            ? 0.0
                            : settledProfit.divide(totalStaked, 6, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100))
                            .doubleValue();

                    return new StandingsRow(
                            user.getId(),
                            user.getDisplayName(),
                            settledProfit,
                            openExposure,
                            currentBankroll,
                            totalStaked,
                            roi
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
