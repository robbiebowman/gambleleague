package com.example.gambleleague;

import com.example.gambleleague.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Comprehensive integration test simulating the full frontend flow:
 * 1. Create multiple users (sign up)
 * 2. User 1 creates a league
 * 3. Users 2 and 3 join via share code
 * 4. Each user places bets
 * 5. Some bets are settled
 * 6. Verify standings with PENDING and POTENTIAL columns
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@org.springframework.test.context.ActiveProfiles("test")
class FullFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LeagueRepository leagueRepository;

    @Autowired
    private BetRepository betRepository;

    // Test data holders
    private Long user1Id;
    private Long user2Id;
    private Long user3Id;
    private Long leagueId;
    private String shareCode;
    private Long user1BetId;
    private Long user2BetId;
    private Long user3BetId;

    @BeforeAll
    void setUp() {
        // Clean up any existing test data
        betRepository.deleteAll();
        leagueRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ========================================
    // STEP 1: USER REGISTRATION (Sign Up)
    // ========================================

    @Test
    @Order(1)
    @DisplayName("1. User 1 (alice) signs up with username only")
    void user1SignsUp() throws Exception {
        String requestBody = """
            {
                "username": "alice",
                "password": "password123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.password").doesNotExist()) // Password should not be returned
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user1Id = response.get("id").asLong();
        
        assertThat(user1Id).isNotNull();
        System.out.println("✅ User 1 (alice) created with ID: " + user1Id);
    }

    @Test
    @Order(2)
    @DisplayName("2. User 2 (bob) signs up with username only")
    void user2SignsUp() throws Exception {
        String requestBody = """
            {
                "username": "bob",
                "password": "password123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("bob"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user2Id = response.get("id").asLong();
        
        System.out.println("✅ User 2 (bob) created with ID: " + user2Id);
    }

    @Test
    @Order(3)
    @DisplayName("3. User 3 (charlie) signs up with username only")
    void user3SignsUp() throws Exception {
        String requestBody = """
            {
                "username": "charlie",
                "password": "password123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("charlie"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user3Id = response.get("id").asLong();
        
        System.out.println("✅ User 3 (charlie) created with ID: " + user3Id);
    }

    // ========================================
    // STEP 2: USER LOGIN VERIFICATION
    // ========================================

    @Test
    @Order(4)
    @DisplayName("4. Users can login with username and password")
    void usersCanLogin() throws Exception {
        // Alice logs in
        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "username": "alice",
                                "password": "password123"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));

        // Wrong password should fail
        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "username": "alice",
                                "password": "wrongpassword"
                            }
                            """))
                .andExpect(status().isUnauthorized());

        System.out.println("✅ Login verification passed");
    }

    // ========================================
    // STEP 3: LEAGUE CREATION
    // ========================================

    @Test
    @Order(5)
    @DisplayName("5. Alice creates a league")
    void aliceCreatesLeague() throws Exception {
        String requestBody = String.format("""
            {
                "name": "NFL Season 2025",
                "description": "Friendly NFL betting competition",
                "currency": "$",
                "startingBankroll": 1000,
                "rules": "No parlays allowed",
                "creatorUserId": %d
            }
            """, user1Id);

        MvcResult result = mockMvc.perform(post("/api/leagues")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("NFL Season 2025"))
                .andExpect(jsonPath("$.shareCode").exists())
                .andExpect(jsonPath("$.startingBankroll").value(1000))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        leagueId = response.get("id").asLong();
        shareCode = response.get("shareCode").asText();
        
        assertThat(shareCode).hasSize(8);
        System.out.println("✅ League created with ID: " + leagueId + ", Share Code: " + shareCode);
    }

    // ========================================
    // STEP 4: OTHER USERS JOIN VIA SHARE CODE
    // ========================================

    @Test
    @Order(6)
    @DisplayName("6. Bob joins the league using share code")
    void bobJoinsLeague() throws Exception {
        String requestBody = String.format("""
            {
                "shareCode": "%s",
                "userId": %d
            }
            """, shareCode, user2Id);

        mockMvc.perform(post("/api/leagues/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("NFL Season 2025"));

        System.out.println("✅ Bob joined the league");
    }

    @Test
    @Order(7)
    @DisplayName("7. Charlie joins the league using share code")
    void charlieJoinsLeague() throws Exception {
        String requestBody = String.format("""
            {
                "shareCode": "%s",
                "userId": %d
            }
            """, shareCode, user3Id);

        mockMvc.perform(post("/api/leagues/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        System.out.println("✅ Charlie joined the league");
    }

    @Test
    @Order(8)
    @DisplayName("8. Invalid share code is rejected")
    void invalidShareCodeRejected() throws Exception {
        String requestBody = String.format("""
            {
                "shareCode": "INVALID1",
                "userId": %d
            }
            """, user1Id);

        mockMvc.perform(post("/api/leagues/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound());

        System.out.println("✅ Invalid share code correctly rejected");
    }

    // ========================================
    // STEP 5: VERIFY INITIAL STANDINGS
    // ========================================

    @Test
    @Order(9)
    @DisplayName("9. Initial standings show all 3 users with $1000 bankroll")
    void verifyInitialStandings() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/standings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();

        JsonNode standings = objectMapper.readTree(result.getResponse().getContentAsString());
        
        for (JsonNode row : standings) {
            BigDecimal bankroll = new BigDecimal(row.get("currentBankroll").asText());
            BigDecimal profit = new BigDecimal(row.get("settledProfit").asText());
            BigDecimal pending = new BigDecimal(row.get("pendingStakes").asText());
            BigDecimal potential = new BigDecimal(row.get("potentialBalance").asText());
            
            assertThat(bankroll).isEqualByComparingTo("1000");
            assertThat(profit).isEqualByComparingTo("0");
            assertThat(pending).isEqualByComparingTo("0");
            assertThat(potential).isEqualByComparingTo("1000");
        }
        
        System.out.println("✅ Initial standings verified - all users at $1000");
    }

    // ========================================
    // STEP 6: PLACE BETS
    // ========================================

    @Test
    @Order(10)
    @DisplayName("10. Alice places a $100 bet at 2.0 odds")
    void alicePlacesBet() throws Exception {
        String requestBody = String.format("""
            {
                "userId": %d,
                "event": "Chiefs vs Ravens",
                "market": "Chiefs ML",
                "odds": 2.0,
                "stake": 100,
                "settlementDate": "2027-12-15",
                "notes": "Feeling good about this one"
            }
            """, user1Id);

        MvcResult result = mockMvc.perform(post("/api/leagues/" + leagueId + "/bets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.event").value("Chiefs vs Ravens"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user1BetId = response.get("id").asLong();
        
        System.out.println("✅ Alice placed bet ID: " + user1BetId);
    }

    @Test
    @Order(11)
    @DisplayName("11. Bob places a $200 bet at 1.5 odds")
    void bobPlacesBet() throws Exception {
        String requestBody = String.format("""
            {
                "userId": %d,
                "event": "Bills vs Dolphins",
                "market": "Bills -3.5",
                "odds": 1.5,
                "stake": 200,
                "settlementDate": "2027-12-15"
            }
            """, user2Id);

        MvcResult result = mockMvc.perform(post("/api/leagues/" + leagueId + "/bets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user2BetId = response.get("id").asLong();
        
        System.out.println("✅ Bob placed bet ID: " + user2BetId);
    }

    @Test
    @Order(12)
    @DisplayName("12. Charlie places a $150 bet at 3.0 odds")
    void charliePlacesBet() throws Exception {
        String requestBody = String.format("""
            {
                "userId": %d,
                "event": "Cowboys vs Eagles",
                "market": "Over 45.5",
                "odds": 3.0,
                "stake": 150,
                "settlementDate": "2027-12-15"
            }
            """, user3Id);

        MvcResult result = mockMvc.perform(post("/api/leagues/" + leagueId + "/bets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        user3BetId = response.get("id").asLong();
        
        System.out.println("✅ Charlie placed bet ID: " + user3BetId);
    }

    // ========================================
    // STEP 7: VERIFY STANDINGS WITH PENDING BETS
    // ========================================

    @Test
    @Order(13)
    @DisplayName("13. Standings show correct PENDING and POTENTIAL after bets placed")
    void verifyStandingsWithPendingBets() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/standings"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode standings = objectMapper.readTree(result.getResponse().getContentAsString());
        
        System.out.println("\n📊 STANDINGS AFTER PENDING BETS:");
        System.out.println("--------------------------------");
        
        for (JsonNode row : standings) {
            String userName = row.get("userName").asText();
            BigDecimal bankroll = new BigDecimal(row.get("currentBankroll").asText());
            BigDecimal profit = new BigDecimal(row.get("settledProfit").asText());
            BigDecimal pending = new BigDecimal(row.get("pendingStakes").asText());
            BigDecimal potential = new BigDecimal(row.get("potentialBalance").asText());
            
            System.out.printf("%s: Bankroll=$%.2f, Profit=$%.2f, Pending=$%.2f, Potential=$%.2f%n",
                    userName, bankroll, profit, pending, potential);
            
            // All profits should still be 0 (no settled bets)
            assertThat(profit).isEqualByComparingTo("0");
            
            // Verify each user's specific values
            if (userName.equals("alice")) {
                assertThat(bankroll).isEqualByComparingTo("900");  // 1000 - 100 pending
                assertThat(pending).isEqualByComparingTo("100");
                assertThat(potential).isEqualByComparingTo("1100"); // 900 + (100 * 2.0)
            } else if (userName.equals("bob")) {
                assertThat(bankroll).isEqualByComparingTo("800");  // 1000 - 200 pending
                assertThat(pending).isEqualByComparingTo("200");
                assertThat(potential).isEqualByComparingTo("1100"); // 800 + (200 * 1.5)
            } else if (userName.equals("charlie")) {
                assertThat(bankroll).isEqualByComparingTo("850");  // 1000 - 150 pending
                assertThat(pending).isEqualByComparingTo("150");
                assertThat(potential).isEqualByComparingTo("1300"); // 850 + (150 * 3.0)
            }
        }
        
        System.out.println("✅ Pending bets standings verified");
    }

    // ========================================
    // STEP 8: BET REDACTION FOR NON-OWNERS
    // ========================================

    @Test
    @Order(14)
    @DisplayName("14. Pending bets are redacted when viewed by other users")
    void pendingBetsRedactedForOthers() throws Exception {
        // Bob viewing Alice's bets - should see SECRET
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/users/" + user1Id + "/bets")
                        .param("requestingUserId", user2Id.toString()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode bets = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode aliceBet = bets.get(0);
        
        assertThat(aliceBet.get("event").asText()).isEqualTo("🔒 SECRET");
        assertThat(aliceBet.get("market").asText()).isEqualTo("🔒 SECRET");
        // Odds and stake should still be visible
        assertThat(aliceBet.get("odds").asDouble()).isEqualTo(2.0);
        assertThat(aliceBet.get("stake").asDouble()).isEqualTo(100.0);
        
        System.out.println("✅ Pending bets correctly redacted for non-owners");
    }

    @Test
    @Order(15)
    @DisplayName("15. Owner can see their own pending bet details")
    void ownerCanSeeOwnBets() throws Exception {
        // Alice viewing her own bets
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/users/" + user1Id + "/bets")
                        .param("requestingUserId", user1Id.toString()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode bets = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode aliceBet = bets.get(0);
        
        assertThat(aliceBet.get("event").asText()).isEqualTo("Chiefs vs Ravens");
        assertThat(aliceBet.get("market").asText()).isEqualTo("Chiefs ML");
        
        System.out.println("✅ Owner can see their own pending bet details");
    }

    // ========================================
    // STEP 9: SETTLE BETS
    // ========================================

    @Test
    @Order(16)
    @DisplayName("16. Alice's bet is settled as WON")
    void aliceBetWins() throws Exception {
        mockMvc.perform(post("/api/bets/" + user1BetId + "/settle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "status": "WON"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WON"));

        System.out.println("✅ Alice's bet settled as WON (+$100 profit)");
    }

    @Test
    @Order(17)
    @DisplayName("17. Bob's bet is settled as LOST")
    void bobBetLoses() throws Exception {
        mockMvc.perform(post("/api/bets/" + user2BetId + "/settle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "status": "LOST"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"));

        System.out.println("✅ Bob's bet settled as LOST (-$200 profit)");
    }

    // Charlie's bet remains PENDING

    // ========================================
    // STEP 10: VERIFY FINAL STANDINGS
    // ========================================

    @Test
    @Order(18)
    @DisplayName("18. Final standings are correct after settlements")
    void verifyFinalStandings() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/standings"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode standings = objectMapper.readTree(result.getResponse().getContentAsString());
        
        System.out.println("\n📊 FINAL STANDINGS:");
        System.out.println("-------------------");
        
        for (JsonNode row : standings) {
            String userName = row.get("userName").asText();
            BigDecimal bankroll = new BigDecimal(row.get("currentBankroll").asText());
            BigDecimal profit = new BigDecimal(row.get("settledProfit").asText());
            BigDecimal pending = new BigDecimal(row.get("pendingStakes").asText());
            BigDecimal potential = new BigDecimal(row.get("potentialBalance").asText());
            
            System.out.printf("%s: Bankroll=$%.2f, Profit=$%.2f, Pending=$%.2f, Potential=$%.2f%n",
                    userName, bankroll, profit, pending, potential);
            
            if (userName.equals("alice")) {
                // Alice won: 1000 + 100 profit = 1100, no pending
                assertThat(profit).isEqualByComparingTo("100");
                assertThat(bankroll).isEqualByComparingTo("1100");
                assertThat(pending).isEqualByComparingTo("0");
                assertThat(potential).isEqualByComparingTo("1100");
            } else if (userName.equals("bob")) {
                // Bob lost: 1000 - 200 = 800, no pending
                assertThat(profit).isEqualByComparingTo("-200");
                assertThat(bankroll).isEqualByComparingTo("800");
                assertThat(pending).isEqualByComparingTo("0");
                assertThat(potential).isEqualByComparingTo("800");
            } else if (userName.equals("charlie")) {
                // Charlie still has pending bet
                assertThat(profit).isEqualByComparingTo("0");
                assertThat(bankroll).isEqualByComparingTo("850");  // 1000 - 150 pending
                assertThat(pending).isEqualByComparingTo("150");
                assertThat(potential).isEqualByComparingTo("1300"); // 850 + (150 * 3.0)
            }
        }
        
        // Verify ranking order (by bankroll descending)
        String firstPlace = standings.get(0).get("userName").asText();
        assertThat(firstPlace).isEqualTo("alice"); // $1100 bankroll
        
        System.out.println("\n🏆 Alice is in 1st place with $1100 bankroll!");
        System.out.println("✅ Final standings verified correctly");
    }

    // ========================================
    // STEP 11: SETTLED BETS VISIBLE TO ALL
    // ========================================

    @Test
    @Order(19)
    @DisplayName("19. Settled bets are visible to all users (not redacted)")
    void settledBetsVisibleToAll() throws Exception {
        // Bob viewing Alice's bets (which includes her settled bet)
        MvcResult result = mockMvc.perform(get("/api/leagues/" + leagueId + "/users/" + user1Id + "/bets")
                        .param("requestingUserId", user2Id.toString()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode bets = objectMapper.readTree(result.getResponse().getContentAsString());
        
        // Find the settled bet (should not be redacted)
        for (JsonNode bet : bets) {
            if (!bet.get("status").asText().equals("PENDING")) {
                assertThat(bet.get("event").asText()).isEqualTo("Chiefs vs Ravens");
                assertThat(bet.get("market").asText()).isEqualTo("Chiefs ML");
                System.out.println("✅ Settled bets are visible to all users");
                return;
            }
        }
    }

    // ========================================
    // STEP 12: BANKROLL PROTECTION
    // ========================================

    @Test
    @Order(20)
    @DisplayName("20. Users cannot bet more than their available bankroll")
    void bankrollProtection() throws Exception {
        // Bob has $800 bankroll, try to bet $900
        String requestBody = String.format("""
            {
                "userId": %d,
                "event": "Test Event",
                "market": "Test Market",
                "odds": 2.0,
                "stake": 900,
                "settlementDate": "2027-12-20"
            }
            """, user2Id);

        mockMvc.perform(post("/api/leagues/" + leagueId + "/bets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        System.out.println("✅ Bankroll protection working - excessive bet rejected");
    }

    // ========================================
    // STEP 13: DUPLICATE USERNAME REJECTED
    // ========================================

    @Test
    @Order(21)
    @DisplayName("21. Duplicate username registration is rejected")
    void duplicateUsernameRejected() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "username": "alice",
                                "password": "password456"
                            }
                            """))
                .andExpect(status().isConflict());

        System.out.println("✅ Duplicate username correctly rejected");
    }

    // ========================================
    // STEP 14: USER'S LEAGUES ENDPOINT
    // ========================================

    @Test
    @Order(22)
    @DisplayName("22. User can fetch their leagues with share codes")
    void userCanFetchTheirLeagues() throws Exception {
        mockMvc.perform(get("/api/users/" + user1Id + "/leagues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("NFL Season 2025"))
                .andExpect(jsonPath("$[0].shareCode").value(shareCode));

        System.out.println("✅ User can fetch their leagues with share codes");
    }

    // ========================================
    // SUMMARY
    // ========================================

    @Test
    @Order(99)
    @DisplayName("✅ FULL INTEGRATION TEST COMPLETE")
    void testSummary() {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("🎉 FULL INTEGRATION TEST COMPLETED SUCCESSFULLY!");
        System.out.println("=".repeat(60));
        System.out.println("\nTest Coverage:");
        System.out.println("  ✅ User registration with username (no email)");
        System.out.println("  ✅ User login authentication");
        System.out.println("  ✅ League creation with share code");
        System.out.println("  ✅ Join league via share code");
        System.out.println("  ✅ Invalid share code rejection");
        System.out.println("  ✅ Initial standings verification");
        System.out.println("  ✅ Bet placement");
        System.out.println("  ✅ PENDING column in standings");
        System.out.println("  ✅ POTENTIAL column in standings");
        System.out.println("  ✅ Pending bet redaction for non-owners");
        System.out.println("  ✅ Owner can see own pending bets");
        System.out.println("  ✅ Bet settlement (WON/LOST)");
        System.out.println("  ✅ Final standings calculation");
        System.out.println("  ✅ Settled bets visible to all");
        System.out.println("  ✅ Bankroll protection");
        System.out.println("  ✅ Duplicate username rejection");
        System.out.println("  ✅ User leagues with share codes");
        System.out.println("\n" + "=".repeat(60));
    }
}
