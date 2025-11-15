#!/bin/bash
# Script to switch to Java 21 for this project

# Check if Java 21 is installed
JAVA_21_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null)

if [ -z "$JAVA_21_HOME" ]; then
    echo "Java 21 not found. Please install it first:"
    echo "  brew install --cask temurin@21"
    echo "  or download from https://adoptium.net/temurin/releases/?version=21"
    exit 1
fi

export JAVA_HOME="$JAVA_21_HOME"
export PATH="$JAVA_HOME/bin:$PATH"

echo "Switched to Java 21:"
java -version

