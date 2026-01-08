-- Seed data for local development
-- Delete this file when no longer needed

-- Test user (password: "password123" - BCrypt hashed)
INSERT INTO users (username, password, coins, created_at)
VALUES ('test', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 0, NOW());

-- Test league
INSERT INTO leagues (name, description, currency, starting_bankroll, share_code, rules, creator_user_id, created_at, updated_at)
VALUES ('test league', 'Whatever', 'USD', 1000.00, '330C310E', NULL, 1, NOW(), NOW());

-- Link user to league
INSERT INTO user_leagues (user_id, league_id) VALUES (1, 1);

-- Test bet
INSERT INTO bets (event, market, odds, stake, settlement_date, status, notes, league_id, user_id, created_at)
VALUES ('Test event', 'Test market', 1.50, 199.00, '2026-05-09', 'PENDING', 'My notes are here', 1, 1, NOW());
