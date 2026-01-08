# Local Development Setup

## Frontend

You have a basic frontend! It's a Thymeleaf template that shows leagues at `http://localhost:8080`.

## MySQL Database Setup

### Option 1: Install MySQL via Homebrew (Recommended for macOS)

```bash
# Install MySQL
brew install mysql

# Start MySQL service
brew services start mysql

# Run the setup script
./setup-mysql.sh
```

### Option 2: Use Docker (Quick & Easy)

If you have Docker installed:

```bash
# Start MySQL in a container
docker run --name gamble-mysql \
  -e MYSQL_ROOT_PASSWORD=password \
  -e MYSQL_DATABASE=gamble_league \
  -p 3306:3306 \
  -d mysql:8.0

# The database will be ready in a few seconds
# Use these credentials:
#   MYSQL_USERNAME=root
#   MYSQL_PASSWORD=password
```

To stop the container later:
```bash
docker stop gamble-mysql
docker rm gamble-mysql
```

### Option 3: Manual Setup

1. Install MySQL from https://dev.mysql.com/downloads/mysql/
2. Start MySQL service
3. Create the database:

```sql
CREATE DATABASE gamble_league CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

4. Update credentials in `src/main/resources/application.yml` or set environment variables:

```bash
export MYSQL_USERNAME=root
export MYSQL_PASSWORD=your_password
```

## Running the Application

```bash
# Make sure MySQL is running first!

# Set credentials (if not using defaults)
export MYSQL_USERNAME=root
export MYSQL_PASSWORD=password

# Run the app
./mvnw spring-boot:run
```

Then open: **http://localhost:8080**

## Testing the API

The frontend at `http://localhost:8080` shows a basic dashboard. You can also test the REST API directly:

### Create a User (via SQL or future endpoint)
```sql
INSERT INTO users (email, display_name) VALUES ('test@example.com', 'Test User');
```

### Create a League
```bash
curl -X POST http://localhost:8080/api/leagues \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test League",
    "description": "My test league",
    "currency": "USD",
    "startingBankroll": 1000,
    "rules": "Test rules",
    "creatorUserId": 1
  }'
```

### Add User to League
```bash
curl -X POST http://localhost:8080/api/leagues/1/users \
  -H "Content-Type: application/json" \
  -d '{"userId": 1}'
```

### Add a Bet
```bash
curl -X POST http://localhost:8080/api/leagues/1/bets \
  -H "Content-Type: application/json" \
  -d '{
    "userId": 1,
    "event": "Chiefs vs 49ers",
    "market": "Chiefs ML",
    "odds": 1.90,
    "stake": 100,
    "settlementDate": "2024-12-31",
    "notes": "Test bet"
  }'
```

### View League Details
```bash
curl http://localhost:8080/api/leagues/1
```

## Troubleshooting

- **Connection refused**: Make sure MySQL is running (`brew services list` or `docker ps`)
- **Access denied**: Check your MySQL username/password
- **Database doesn't exist**: Run the setup script or create it manually
- **Port 8080 in use**: Change the port in `application.yml` or stop the other service

