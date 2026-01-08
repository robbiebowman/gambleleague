package com.example.gambleleague.web;

import com.example.gambleleague.domain.Bet;
import com.example.gambleleague.domain.BetStatus;
import com.example.gambleleague.domain.League;
import com.example.gambleleague.repository.BetRepository;
import com.example.gambleleague.service.LeagueService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leagues")
public class LeagueController {

    private final LeagueService leagueService;
    private final BetRepository betRepository;

    public LeagueController(LeagueService leagueService, BetRepository betRepository) {
        this.leagueService = leagueService;
        this.betRepository = betRepository;
    }

    // Removed: GET /api/leagues - users should not be able to browse all leagues
    // Users can only join leagues by share code

    @GetMapping("/{id}")
    public League getLeague(@PathVariable("id") Long id) {
        return leagueService.getLeague(id);
    }

    @PostMapping("/join")
    public ResponseEntity<LeagueJoinResponse> joinByShareCode(@RequestBody JoinByShareCodeRequest request) {
        try {
            League league = leagueService.joinLeagueByShareCode(request.shareCode(), request.userId());
            return ResponseEntity.ok(new LeagueJoinResponse(
                    league.getId(),
                    league.getName(),
                    league.getDescription(),
                    league.getCurrency(),
                    league.getStartingBankroll().doubleValue(),
                    league.getShareCode(),
                    league.getUsers().size()
            ));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<?> leaveLeague(@PathVariable("id") Long id, @RequestBody LeaveLeagueRequest request) {
        try {
            leagueService.leaveLeague(id, request.userId());
            return ResponseEntity.ok().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    public record LeaveLeagueRequest(Long userId) {}

    @PostMapping
    public ResponseEntity<League> createLeague(@RequestBody CreateLeagueRequest request) {
        League league = leagueService.createLeague(
                request.name(),
                request.description(),
                request.currency(),
                request.startingBankroll(),
                request.rules(),
                request.creatorUserId()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(league);
    }

    @PostMapping("/{id}/users")
    public ResponseEntity<Void> addUserToLeague(
            @PathVariable("id") Long id,
            @RequestBody AddUserToLeagueRequest request) {
        leagueService.addUserToLeague(id, request.userId());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/{id}/standings")
    @Transactional(readOnly = true)
    public ResponseEntity<List<LeagueService.StandingsRow>> getStandings(@PathVariable("id") Long id) {
        League league = leagueService.getLeague(id);
        List<LeagueService.StandingsRow> standings = leagueService.computeStandings(league);
        return ResponseEntity.ok(standings);
    }

    @GetMapping("/{leagueId}/users/{userId}/bets")
    public ResponseEntity<List<BetResponse>> getUserBetsInLeague(
            @PathVariable("leagueId") Long leagueId,
            @PathVariable("userId") Long userId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "requestingUserId", required = false) Long requestingUserId) {
        
        // Direct query - no lazy loading issues
        List<Bet> userBets = betRepository.findByLeagueIdAndUserIdOrderByCreatedAtDesc(leagueId, userId);
        
        // Filter by status if provided
        if (status != null && !status.isEmpty()) {
            userBets = userBets.stream()
                    .filter(bet -> {
                        if ("pending".equalsIgnoreCase(status)) {
                            return bet.getStatus() == BetStatus.PENDING;
                        }
                        if ("settled".equalsIgnoreCase(status)) {
                            return bet.getStatus() != BetStatus.PENDING;
                        }
                        return true;
                    })
                    .toList();
        }
        
        // Check if the viewer is the bet owner - if not, redact pending bet details
        boolean isOwner = userId.equals(requestingUserId);
        
        List<BetResponse> response = userBets.stream()
                .map(bet -> BetResponse.fromBet(bet, isOwner))
                .toList();
        
        return ResponseEntity.ok(response);
    }

    public record BetResponse(
            Long id,
            String event,
            String market,
            BigDecimal odds,
            BigDecimal stake,
            LocalDate settlementDate,
            String status,
            BigDecimal resultProfitOverride,
            String notes,
            String createdAt
    ) {
        private static final String SECRET = "🔒 SECRET";
        
        public static BetResponse fromBet(Bet bet, boolean isOwner) {
            // If it's a PENDING bet and viewer is not the owner, redact sensitive info
            boolean shouldRedact = !isOwner && bet.getStatus() == BetStatus.PENDING;
            
            return new BetResponse(
                    bet.getId(),
                    shouldRedact ? SECRET : bet.getEvent(),
                    shouldRedact ? SECRET : bet.getMarket(),
                    bet.getOdds(),     // Always show odds
                    bet.getStake(),    // Always show stake
                    bet.getSettlementDate(),  // Always show settlement date
                    bet.getStatus().name(),
                    bet.getResultProfitOverride(),
                    shouldRedact ? null : bet.getNotes(),
                    bet.getCreatedAt() != null ? bet.getCreatedAt().toString() : null
            );
        }
    }

    @PostMapping("/{id}/bets")
    public ResponseEntity<?> addBet(
            @PathVariable("id") Long id,
            @RequestBody AddBetRequest request) {
        try {
            Bet bet = leagueService.addBet(
                    id,
                    request.userId(),
                    request.event(),
                    request.market(),
                    request.odds(),
                    request.stake(),
                    request.settlementDate(),
                    request.notes()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(bet);
        } catch (IllegalArgumentException e) {
            // Validation errors (bad input)
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            // Business rule violations (bankroll exceeded, not a member, etc.)
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    public record CreateLeagueRequest(
            String name,
            String description,
            String currency,
            BigDecimal startingBankroll,
            String rules,
            Long creatorUserId
    ) {}

    public record AddUserToLeagueRequest(
            Long userId
    ) {}

    public record JoinByShareCodeRequest(
            String shareCode,
            Long userId
    ) {}

    public record LeagueJoinResponse(
            Long id,
            String name,
            String description,
            String currency,
            double startingBankroll,
            String shareCode,
            int memberCount
    ) {}

    public record AddBetRequest(
            Long userId,
            String event,
            String market,
            BigDecimal odds,
            BigDecimal stake,
            LocalDate settlementDate,
            String notes
    ) {}
}
