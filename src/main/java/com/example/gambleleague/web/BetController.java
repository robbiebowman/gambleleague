package com.example.gambleleague.web;

import com.example.gambleleague.domain.Bet;
import com.example.gambleleague.domain.BetStatus;
import com.example.gambleleague.service.LeagueService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/bets")
public class BetController {

    private final LeagueService leagueService;

    public BetController(LeagueService leagueService) {
        this.leagueService = leagueService;
    }

    @PostMapping("/{betId}/settle")
    public ResponseEntity<Bet> settleBet(
            @PathVariable("betId") Long betId,
            @RequestBody SettleBetRequest request) {
        Bet bet = leagueService.settleBet(betId, request.status(), request.resultProfitOverride());
        return ResponseEntity.ok(bet);
    }

    public record SettleBetRequest(
            BetStatus status,
            BigDecimal resultProfitOverride
    ) {}
}
