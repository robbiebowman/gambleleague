-- Seed data for local development
-- Password for all users: "password" (BCrypt hashed)

-- Users
INSERT INTO users (username, password, coins, created_at) VALUES
('alice', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 0, NOW() - INTERVAL '30' DAY),
('bob', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 0, NOW() - INTERVAL '28' DAY),
('charlie', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 0, NOW() - INTERVAL '25' DAY);

-- Leagues
INSERT INTO leagues (name, description, currency, starting_bankroll, share_code, rules, creator_user_id, created_at, updated_at) VALUES
('Premier League Punters', 'Football betting league for the 2025/26 season', 'GBP', 500.00, 'PREM2024', 'No live betting, max stake 100', 1, NOW() - INTERVAL '20' DAY, NOW()),
('NBA Ballers', 'Basketball betting competition', 'USD', 1000.00, 'NBA2024', NULL, 2, NOW() - INTERVAL '15' DAY, NOW());

-- User-League memberships (all 3 users in league 1, alice and bob in league 2)
INSERT INTO user_leagues (user_id, league_id) VALUES
(1, 1), (2, 1), (3, 1),
(1, 2), (2, 2);

-- Bets for league 1 (Premier League Punters)
INSERT INTO bets (event, market, odds, stake, settlement_date, status, notes, league_id, user_id, created_at) VALUES
-- Alice's bets
('Man City vs Liverpool', 'Man City to win', 2.10, 50.00, '2026-01-15', 'PENDING', 'City looking strong at home', 1, 1, NOW() - INTERVAL '2' DAY),
('Arsenal vs Chelsea', 'Over 2.5 goals', 1.85, 30.00, '2026-01-08', 'WON', NULL, 1, 1, NOW() - INTERVAL '5' DAY),
('Tottenham vs Man United', 'Both teams to score', 1.70, 40.00, '2026-01-05', 'LOST', 'Regret this one', 1, 1, NOW() - INTERVAL '7' DAY),
-- Bob's bets
('Newcastle vs Brighton', 'Newcastle ML', 1.65, 60.00, '2026-01-12', 'PENDING', NULL, 1, 2, NOW() - INTERVAL '1' DAY),
('Everton vs Wolves', 'Draw', 3.20, 25.00, '2026-01-06', 'WON', 'Called it!', 1, 2, NOW() - INTERVAL '6' DAY),
-- Charlie's bets
('West Ham vs Fulham', 'West Ham -1', 2.40, 35.00, '2026-01-14', 'PENDING', 'Hammers on a roll', 1, 3, NOW() - INTERVAL '12' HOUR),
('Aston Villa vs Bournemouth', 'Under 2.5 goals', 2.00, 50.00, '2026-01-04', 'LOST', NULL, 1, 3, NOW() - INTERVAL '8' DAY);

-- Bets for league 2 (NBA Ballers)
INSERT INTO bets (event, market, odds, stake, settlement_date, status, notes, league_id, user_id, created_at) VALUES
-- Alice's bets
('Lakers vs Celtics', 'Lakers ML', 1.95, 100.00, '2026-01-20', 'PENDING', 'LeBron revenge game', 2, 1, NOW() - INTERVAL '1' DAY),
('Warriors vs Bucks', 'Over 225.5', 1.90, 75.00, '2026-01-10', 'WON', NULL, 2, 1, NOW() - INTERVAL '4' DAY),
-- Bob's bets
('Nuggets vs Heat', 'Nuggets -5.5', 1.85, 80.00, '2026-01-18', 'PENDING', 'Jokic MVP form', 2, 2, NOW() - INTERVAL '6' HOUR),
('Suns vs Clippers', 'Suns to win', 2.20, 50.00, '2026-01-09', 'LOST', NULL, 2, 2, NOW() - INTERVAL '3' DAY);

-- Comments on bets
INSERT INTO comments (content, bet_id, user_id, created_at) VALUES
-- Comments on Alice's Man City bet (bet 1)
('Bold pick! City have been inconsistent lately', 1, 2, NOW() - INTERVAL '1' DAY),
('I agree, City looking strong at home this season', 1, 3, NOW() - INTERVAL '12' HOUR),
('Gonna tail this one', 1, 2, NOW() - INTERVAL '6' HOUR),
-- Comments on Bob's Newcastle bet (bet 4)
('Newcastle are flying right now', 4, 1, NOW() - INTERVAL '10' HOUR),
('Careful, Brighton always show up against big teams', 4, 3, NOW() - INTERVAL '8' HOUR),
-- Comments on Charlie's West Ham bet (bet 6)
('West Ham -1 is risky, Fulham are solid', 6, 1, NOW() - INTERVAL '6' HOUR),
('Love the confidence!', 6, 2, NOW() - INTERVAL '4' HOUR),
-- Comments on Alice's Lakers bet (bet 8)
('Finals rematch! This should be good', 8, 2, NOW() - INTERVAL '18' HOUR);

-- Reactions on bets
INSERT INTO reactions (emoji, bet_id, user_id, created_at) VALUES
-- Reactions on Alice's Man City bet (bet 1)
('🔥', 1, 2, NOW() - INTERVAL '1' DAY),
('👍', 1, 3, NOW() - INTERVAL '23' HOUR),
('🔥', 1, 3, NOW() - INTERVAL '20' HOUR),
-- Reactions on Alice's Arsenal bet (bet 2)
('💯', 2, 2, NOW() - INTERVAL '4' DAY),
('🏆', 2, 3, NOW() - INTERVAL '4' DAY),
-- Reactions on Bob's Newcastle bet (bet 4)
('👍', 4, 1, NOW() - INTERVAL '20' HOUR),
('👀', 4, 3, NOW() - INTERVAL '18' HOUR),
-- Reactions on Charlie's West Ham bet (bet 6)
('😅', 6, 1, NOW() - INTERVAL '10' HOUR),
('🤞', 6, 2, NOW() - INTERVAL '8' HOUR),
-- Reactions on Alice's Lakers bet (bet 8)
('🔥', 8, 2, NOW() - INTERVAL '16' HOUR),
('🏀', 8, 2, NOW() - INTERVAL '14' HOUR);

-- Comment reactions
INSERT INTO comment_reactions (emoji, comment_id, user_id, created_at) VALUES
-- Reactions on Bob's first comment (comment 1)
('😂', 1, 1, NOW() - INTERVAL '20' HOUR),
('👍', 1, 3, NOW() - INTERVAL '18' HOUR),
-- Reactions on Charlie's comment (comment 2)
('💯', 2, 1, NOW() - INTERVAL '10' HOUR),
-- Reactions on Alice's comment about Newcastle (comment 4)
('🔥', 4, 2, NOW() - INTERVAL '8' HOUR);

-- Notifications for alice (user 1)
INSERT INTO notifications (type, message, is_read, user_id, actor_user_id, bet_id, comment_id, created_at) VALUES
('REACTION_ON_BET', 'bob reacted 🔥 to your bet', false, 1, 2, 1, NULL, NOW() - INTERVAL '1' DAY),
('REACTION_ON_BET', 'charlie reacted 👍 to your bet', false, 1, 3, 1, NULL, NOW() - INTERVAL '23' HOUR),
('COMMENT_ON_BET', 'bob commented on your bet', false, 1, 2, 1, 1, NOW() - INTERVAL '1' DAY),
('COMMENT_ON_BET', 'charlie commented on your bet', false, 1, 3, 1, 2, NOW() - INTERVAL '12' HOUR),
('REACTION_ON_COMMENT', 'bob reacted 🔥 to your comment', false, 1, 2, 4, 4, NOW() - INTERVAL '8' HOUR),
('COMMENT_ON_THREAD', 'charlie also commented on a bet you commented on', true, 1, 3, 4, 5, NOW() - INTERVAL '8' HOUR);

-- Notifications for bob (user 2)
INSERT INTO notifications (type, message, is_read, user_id, actor_user_id, bet_id, comment_id, created_at) VALUES
('REACTION_ON_BET', 'alice reacted 👍 to your bet', false, 2, 1, 4, NULL, NOW() - INTERVAL '20' HOUR),
('COMMENT_ON_BET', 'alice commented on your bet', false, 2, 1, 4, 4, NOW() - INTERVAL '10' HOUR),
('COMMENT_ON_BET', 'charlie commented on your bet', false, 2, 3, 4, 5, NOW() - INTERVAL '8' HOUR),
('REACTION_ON_COMMENT', 'alice reacted 😂 to your comment', true, 2, 1, 1, 1, NOW() - INTERVAL '20' HOUR),
('COMMENT_ON_THREAD', 'charlie also commented on a bet you commented on', true, 2, 3, 1, 2, NOW() - INTERVAL '12' HOUR);

-- Notifications for charlie (user 3)
INSERT INTO notifications (type, message, is_read, user_id, actor_user_id, bet_id, comment_id, created_at) VALUES
('REACTION_ON_BET', 'alice reacted 😅 to your bet', false, 3, 1, 6, NULL, NOW() - INTERVAL '10' HOUR),
('REACTION_ON_BET', 'bob reacted 🤞 to your bet', false, 3, 2, 6, NULL, NOW() - INTERVAL '8' HOUR),
('COMMENT_ON_BET', 'alice commented on your bet', false, 3, 1, 6, 6, NOW() - INTERVAL '6' HOUR),
('COMMENT_ON_BET', 'bob commented on your bet', false, 3, 2, 6, 7, NOW() - INTERVAL '4' HOUR),
('REACTION_ON_COMMENT', 'alice reacted 💯 to your comment', true, 3, 1, 1, 2, NOW() - INTERVAL '10' HOUR);
