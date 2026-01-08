#!/bin/bash

# Setup script for local MySQL database for gambling app

set -e

echo "🚀 Setting up MySQL for Gambling League App"
echo ""

# Check if MySQL is installed
if ! command -v mysql &> /dev/null; then
    echo "❌ MySQL is not installed."
    echo ""
    echo "To install MySQL on macOS:"
    echo "  1. Install Homebrew (if not already): /bin/bash -c \"\$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)\""
    echo "  2. Install MySQL: brew install mysql"
    echo "  3. Start MySQL service: brew services start mysql"
    echo ""
    echo "Or download MySQL from: https://dev.mysql.com/downloads/mysql/"
    echo ""
    read -p "Press Enter after MySQL is installed and running..."
fi

# Check if MySQL service is running
if ! pgrep -x mysqld > /dev/null; then
    echo "⚠️  MySQL service doesn't appear to be running."
    echo ""
    echo "To start MySQL:"
    echo "  - If installed via Homebrew: brew services start mysql"
    echo "  - If installed via installer: sudo /usr/local/mysql/support-files/mysql.server start"
    echo ""
    read -p "Press Enter after MySQL is started..."
fi

# Get MySQL credentials
echo ""
echo "Enter MySQL root password (or press Enter if no password is set):"
read -s MYSQL_ROOT_PASSWORD

if [ -z "$MYSQL_ROOT_PASSWORD" ]; then
    MYSQL_CMD="mysql -u root"
else
    MYSQL_CMD="mysql -u root -p$MYSQL_ROOT_PASSWORD"
fi

# Create database
echo ""
echo "📦 Creating database 'gamble_league'..."
$MYSQL_CMD <<EOF
CREATE DATABASE IF NOT EXISTS gamble_league CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
SHOW DATABASES LIKE 'gamble_league';
EOF

if [ $? -eq 0 ]; then
    echo "✅ Database 'gamble_league' created successfully!"
else
    echo "❌ Failed to create database. Please check your MySQL credentials."
    exit 1
fi

# Create a dedicated user (optional but recommended)
echo ""
read -p "Create a dedicated MySQL user for the app? (y/n): " CREATE_USER
if [ "$CREATE_USER" = "y" ] || [ "$CREATE_USER" = "Y" ]; then
    echo "Enter username for the app (default: gambleapp):"
    read APP_USERNAME
    APP_USERNAME=${APP_USERNAME:-gambleapp}
    
    echo "Enter password for $APP_USERNAME:"
    read -s APP_PASSWORD
    
    $MYSQL_CMD <<EOF
CREATE USER IF NOT EXISTS '$APP_USERNAME'@'localhost' IDENTIFIED BY '$APP_PASSWORD';
GRANT ALL PRIVILEGES ON gamble_league.* TO '$APP_USERNAME'@'localhost';
FLUSH PRIVILEGES;
EOF
    
    if [ $? -eq 0 ]; then
        echo "✅ User '$APP_USERNAME' created successfully!"
        echo ""
        echo "Update your application.yml or set environment variables:"
        echo "  export MYSQL_USERNAME=$APP_USERNAME"
        echo "  export MYSQL_PASSWORD=$APP_PASSWORD"
    else
        echo "❌ Failed to create user. Using root user instead."
    fi
fi

echo ""
echo "✅ Setup complete!"
echo ""
echo "Next steps:"
echo "  1. Set MySQL credentials (if using custom user):"
echo "     export MYSQL_USERNAME=your_username"
echo "     export MYSQL_PASSWORD=your_password"
echo ""
echo "  2. Run the application:"
echo "     ./mvnw spring-boot:run"
echo ""
echo "  3. Open browser: http://localhost:8080"
echo ""

