package com.example.gambleleague.web;

import com.example.gambleleague.domain.Bet;
import com.example.gambleleague.domain.League;
import com.example.gambleleague.service.LeagueService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/leagues")
public class LeagueController {

    private final LeagueService leagueService;

    public LeagueController(LeagueService leagueService) {
        this.leagueService = leagueService;
    }

    @GetMapping
    public List<League> getLeagues() {
        return leagueService.getLeagues();
    }

    @GetMapping("/{id}")
    public League getLeague(@PathVariable Long id) {
        return leagueService.getLeague(id);
    }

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
            @PathVariable Long id,
            @RequestBody AddUserToLeagueRequest request) {
        leagueService.addUserToLeague(id, request.userId());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/{id}/bets")
    public ResponseEntity<Bet> addBet(
            @PathVariable Long id,
            @RequestBody AddBetRequest request) {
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
