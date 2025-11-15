package com.example.gambleleague;

import com.example.gambleleague.domain.Bet;
import com.example.gambleleague.domain.BetStatus;
import com.example.gambleleague.domain.League;
import com.example.gambleleague.domain.User;
import com.example.gambleleague.repository.UserRepository;
import com.example.gambleleague.service.LeagueService;
import com.example.gambleleague.service.LeagueService.StandingsRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ExtendWith(SpringExtension.class)
@ActiveProfiles("test")
@Transactional
class LeagueLifecycleIntegrationTest {

    @Autowired
    private LeagueService leagueService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void userCreatesLeagueUsersJoinLogBetsAndStandingsUpdate() {
        User creator = userRepository.save(new User("creator@club.com", "Creator"));
        User aliceUser = userRepository.save(new User("alice@club.com", "Alice"));
        User bobUser = userRepository.save(new User("bob@club.com", "Bob"));

        League league = leagueService.createLeague(
                "Season Showdown",
                "Friendly competition for the playoffs.",
                "USD",
                BigDecimal.valueOf(1000),
                "Log bets before kickoff. Decimal odds only.",
                creator.getId()
        );

        League initialDetail = leagueService.getLeague(league.getId());
        assertThat(initialDetail.getCreator().getId()).isEqualTo(creator.getId());
        assertThat(initialDetail.getUsers()).hasSize(0); // Creator is not automatically added

        // Users must join explicitly
        leagueService.addUserToLeague(league.getId(), creator.getId());
        leagueService.addUserToLeague(league.getId(), aliceUser.getId());
        leagueService.addUserToLeague(league.getId(), bobUser.getId());

        Bet creatorBet = leagueService.addBet(
                league.getId(),
                creator.getId(),
                "Chiefs vs 49ers",
                "Chiefs ML",
                new BigDecimal("1.90"),
                new BigDecimal("100"),
                LocalDate.now().plusDays(1),
                "Trusting Mahomes"
        );

        Bet aliceBet = leagueService.addBet(
                league.getId(),
                aliceUser.getId(),
                "Eagles vs Cowboys",
                "Eagles +3.5",
                new BigDecimal("2.10"),
                new BigDecimal("150"),
                LocalDate.now().plusDays(2),
                "Underdog spot"
        );

        Bet bobBet = leagueService.addBet(
                league.getId(),
                bobUser.getId(),
                "Bills vs Dolphins",
                "Bills -2.5",
                new BigDecimal("1.85"),
                new BigDecimal("120"),
                LocalDate.now().plusDays(3),
                "Home field advantage"
        );

        leagueService.settleBet(creatorBet.getId(), BetStatus.WON, null);
        leagueService.settleBet(aliceBet.getId(), BetStatus.LOST, null);
        leagueService.settleBet(bobBet.getId(), BetStatus.WON, null);

        League finalDetail = leagueService.getLeague(league.getId());
        assertThat(finalDetail.getUsers()).hasSize(3);
        
        var standings = leagueService.computeStandings(finalDetail);
        assertThat(standings).hasSize(3);

        Optional<StandingsRow> creatorRow = standings.stream()
                .filter(row -> row.userId().equals(creator.getId()))
                .findFirst();
        Optional<StandingsRow> aliceRow = standings.stream()
                .filter(row -> row.userId().equals(aliceUser.getId()))
                .findFirst();
        Optional<StandingsRow> bobRow = standings.stream()
                .filter(row -> row.userId().equals(bobUser.getId()))
                .findFirst();

        assertThat(creatorRow).isPresent();
        assertThat(aliceRow).isPresent();
        assertThat(bobRow).isPresent();

        assertThat(creatorRow.get().currentBankroll()).isEqualByComparingTo("1090.00");
        assertThat(aliceRow.get().currentBankroll()).isEqualByComparingTo("850.00");
        assertThat(bobRow.get().currentBankroll()).isEqualByComparingTo("1102.00");

        StandingsRow leader = standings.stream()
                .max(Comparator.comparing(StandingsRow::currentBankroll))
                .orElseThrow();
        assertThat(leader.userId()).isEqualTo(bobUser.getId()); // Bob has the highest bankroll (1102.00)
    }

    @Test
    void singleUserSingleBet() {
        // Create user and league
        User user = userRepository.save(new User("user@test.com", "Test User"));
        
        League league = leagueService.createLeague(
                "Simple League",
                "A simple test league",
                "USD",
                BigDecimal.valueOf(1000),
                "Simple rules",
                user.getId()
        );

        // User joins league
        leagueService.addUserToLeague(league.getId(), user.getId());

        // Place a single bet: stake 10, odds 2.0
        Bet bet = leagueService.addBet(
                league.getId(),
                user.getId(),
                "Test Event",
                "Test Market",
                new BigDecimal("2.0"),
                new BigDecimal("10"),
                LocalDate.now().plusDays(1),
                "Test bet"
        );

        // Check bet was created correctly
        assertThat(bet.getStake()).isEqualByComparingTo("10.00");
        assertThat(bet.getOdds()).isEqualByComparingTo("2.00");
        assertThat(bet.getStatus()).isEqualTo(BetStatus.PENDING);

        // Check standings with pending bet
        League detail = leagueService.getLeague(league.getId());
        var standings = leagueService.computeStandings(detail);
        StandingsRow userStanding = standings.stream()
                .filter(row -> row.userId().equals(user.getId()))
                .findFirst()
                .orElseThrow();

        // Starting bankroll 1000, open exposure 10 (pending bet stake)
        assertThat(userStanding.currentBankroll()).isEqualByComparingTo("990.00"); // 1000 - 10
        assertThat(userStanding.openExposure()).isEqualByComparingTo("10.00");
        assertThat(userStanding.settledProfit()).isEqualByComparingTo("0.00");

        // Settle bet as WON
        leagueService.settleBet(bet.getId(), BetStatus.WON, null);

        // Check standings after settlement
        League finalDetail = leagueService.getLeague(league.getId());
        var finalStandings = leagueService.computeStandings(finalDetail);
        StandingsRow finalStanding = finalStandings.stream()
                .filter(row -> row.userId().equals(user.getId()))
                .findFirst()
                .orElseThrow();

        // Starting 1000, profit = 10 * (2.0 - 1) = 10, no open exposure
        assertThat(finalStanding.currentBankroll()).isEqualByComparingTo("1010.00"); // 1000 + 10
        assertThat(finalStanding.openExposure()).isEqualByComparingTo("0.00");
        assertThat(finalStanding.settledProfit()).isEqualByComparingTo("10.00");
    }
}
