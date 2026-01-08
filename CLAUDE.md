# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Run the application (uses H2 in-memory database by default)
./mvnw spring-boot:run

# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=FullFlowIntegrationTest

# Run a single test method
./mvnw test -Dtest=FullFlowIntegrationTest#aliceCreatesLeague

# Build without running tests
./mvnw package -DskipTests
```

## Architecture Overview

Spring Boot 3.3 application for tracking PvP betting leagues. Uses Java 17, Maven, and JPA.

### Layer Structure

- **Domain entities** (`domain/`): `User`, `League`, `Bet`, `BetStatus` - JPA entities with Lombok
- **Repositories** (`repository/`): Spring Data JPA interfaces
- **Services** (`service/`): `LeagueService` contains all business logic including standings calculation, bankroll protection, and bet validation
- **Controllers** (`web/`): REST controllers with request/response DTOs defined as inner records

### Key Business Logic

All core logic lives in `LeagueService`:
- **Standings calculation**: `computeStandings()` computes currentBankroll, settledProfit, pendingStakes, and potentialBalance
- **Bankroll protection**: `addBet()` validates users cannot bet more than available bankroll (starting + profit - pending exposure)
- **Bet settlement**: `settleBet()` handles WON/LOST/VOID status with optional profit override

### Database Configuration

- **Local dev**: H2 in-memory database (default in `application.yml`)
- **Production**: MySQL/RDS (configured in `application-prod.yml`)
- **Tests**: H2 with `application-test.yml` profile

### API Patterns

- Leagues use 8-character share codes for joining (`/api/leagues/join`)
- Pending bets are redacted (show "🔒 SECRET") when viewed by non-owners
- Settled bets are visible to all users
- DTOs are defined as Java records inside controller classes
