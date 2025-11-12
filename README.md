# Betting League MVP (Spring Boot)

Track friendly PvP betting leagues with a Spring Boot + MySQL backend. Leagues define bankroll/rules, players log wagers, and standings update automatically as bets settle.

## Tech Stack

- Spring Boot 3.3 (Web, Data JPA, Validation, Thymeleaf)
- Java 21
- MySQL (or compatible Amazon RDS)
- Maven

## Project Structure

- `src/main/java/com/example/gambleleague` – Application, domain entities, services, REST + Thymeleaf controllers
- `src/main/resources/application.yml` – Database configuration (defaults to local MySQL)
- `src/main/resources/templates/index.html` – Lightweight landing page + REST quick reference

## Getting Started

1. **Configure MySQL**

   ```sql
   CREATE DATABASE gamble_league CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

   Update `spring.datasource` credentials in `application.yml` or export:

   ```bash
   export MYSQL_USERNAME=myuser
   export MYSQL_PASSWORD=secret
   ```

2. **Run the application**

   ```bash
   ./mvnw spring-boot:run
   ```

   or import into your IDE and run `GambleLeagueApplication`.

### Run tests

```bash
mvn test
```

Uses an in-memory H2 database to exercise the full king + players league flow.

3. **Interact with the API**

   - `GET /api/leagues` – list leagues with summaries
   - `POST /api/leagues` – create (JSON body with name, bankroll, buyIn, currency, rules, kingUserId)
   - `GET /api/leagues/{id}` – full detail (players, bets, standings)
   - `POST /api/leagues/{id}/players` – add player
   - `POST /api/leagues/{id}/bets` – log bet
   - `POST /api/bets/{betId}/settle` – settle bet with status + optional profit override

   Open `http://localhost:8080` for a simple dashboard and endpoint summary.

## Domain Model

- **User** – registered person with a role (`KING` or `PLAYER`)
- **League** – core competition metadata (buy-in, starting bankroll, rules, owning king)
- **Player** – league membership tied to a user; optional custom starting bankroll
- **Bet** – ties to a player + league, tracks odds, stake, outcome, settlement
- **Standings** – calculated live from bet history (settled profit, open exposure, ROI)

### Roles

- `KING` users can create leagues and automatically join as players.
- `PLAYER` users can join leagues created by kings and log their own bets.

### Example API Flow

1. Create users (e.g. via SQL or a future admin endpoint).
2. `POST /api/leagues` with body:

   ```json
   {
     "name": "Season Showdown",
     "description": "Friendly competition for the playoffs.",
     "currency": "USD",
     "startingBankroll": 1000,
     "buyIn": 100,
     "rules": "Decimal odds only.",
     "kingUserId": 1
   }
   ```

3. `POST /api/leagues/{id}/players` for each friend:

   ```json
   {
     "name": "Alice",
     "startingBankroll": 1000,
     "userId": 2
   }
   ```

4. `POST /api/leagues/{id}/bets` to log wagers, then `POST /api/bets/{betId}/settle` to grade them.

## Deployment Notes

- Replace the datasource URL with your Amazon RDS endpoint.
- For production, set `spring.jpa.hibernate.ddl-auto=validate` and manage schema migrations (Flyway/Liquibase recommended).
- Customize logging + security (Spring Security) before going live.

## Next Steps / Ideas

- Authentication & invite codes
- Additional bet metadata (sports, bookmaker, tags)
- Automated grading integrations
- Historical bankroll charts + reports
- Authentication / user management endpoints

# gambleleague
