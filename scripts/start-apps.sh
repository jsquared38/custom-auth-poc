#!/bin/bash

# Start Applications Script
# This script starts all three Spring Boot applications

set -e

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "🚀 Starting IAM Demo Applications..."
echo ""
echo "Project root: $PROJECT_ROOT"
echo ""

# Create log directory if it doesn't exist
mkdir -p "$PROJECT_ROOT/output/logs"

# Function to check if a port is in use
check_port() {
    lsof -ti:$1 > /dev/null 2>&1
    return $?
}

# Function to wait for application to start
wait_for_app() {
    local port=$1
    local name=$2
    local max_wait=60
    local waited=0
    
    echo "⏳ Waiting for $name (port $port) to start..."
    while [ $waited -lt $max_wait ]; do
        if curl -sf http://localhost:$port/actuator/health > /dev/null 2>&1 || curl -sf http://localhost:$port > /dev/null 2>&1; then
            echo "✅ $name is ready!"
            return 0
        fi
        sleep 2
        waited=$((waited + 2))
        echo -n "."
    done
    echo ""
    echo "⚠️  $name may not have started properly (timeout after ${max_wait}s)"
    return 1
}

# Check if ports are already in use
if check_port 8000; then
    echo "⚠️  Port 8000 is already in use. Stop the existing Launcher first."
    echo "   Run: ./scripts/stop-apps.sh"
    exit 1
fi

if check_port 8080; then
    echo "⚠️  Port 8080 is already in use. Stop the existing Authorization Server first."
    echo "   Run: ./scripts/stop-apps.sh"
    exit 1
fi

if check_port 9090; then
    echo "⚠️  Port 9090 is already in use. Stop the existing Default Client first."
    echo "   Run: ./scripts/stop-apps.sh"
    exit 1
fi

if check_port 9091; then
    echo "⚠️  Port 9091 is already in use. Stop the existing Advanced Client first."
    echo "   Run: ./scripts/stop-apps.sh"
    exit 1
fi

# Start Launcher
echo "📦 Starting Launcher (port 8000)..."
cd "$PROJECT_ROOT"
mvn spring-boot:run -pl launcher > "$PROJECT_ROOT/output/logs/launcher.log" 2>&1 &
LAUNCHER_PID=$!
echo $LAUNCHER_PID > "$PROJECT_ROOT/output/launcher.pid"
echo "   PID: $LAUNCHER_PID"
echo "   Log: $PROJECT_ROOT/output/logs/launcher.log"
echo ""

# Wait for Launcher to start
wait_for_app 8000 "Launcher"
echo ""

# Start Authorization Server
echo "📦 Starting Authorization Server (port 8080)..."
cd "$PROJECT_ROOT"
mvn spring-boot:run -pl authorization-server > "$PROJECT_ROOT/output/logs/auth-server.log" 2>&1 &
AUTH_SERVER_PID=$!
echo $AUTH_SERVER_PID > "$PROJECT_ROOT/output/auth-server.pid"
echo "   PID: $AUTH_SERVER_PID"
echo "   Log: $PROJECT_ROOT/output/logs/auth-server.log"
echo ""

# Wait for Authorization Server to start
wait_for_app 8080 "Authorization Server"
echo ""

# Start Default Client
echo "📦 Starting Default Client (port 9090)..."
cd "$PROJECT_ROOT"
mvn spring-boot:run -pl default-client > "$PROJECT_ROOT/output/logs/default-client.log" 2>&1 &
DEFAULT_CLIENT_PID=$!
echo $DEFAULT_CLIENT_PID > "$PROJECT_ROOT/output/default-client.pid"
echo "   PID: $DEFAULT_CLIENT_PID"
echo "   Log: $PROJECT_ROOT/output/logs/default-client.log"
echo ""

# Wait for Default Client to start
wait_for_app 9090 "Default Client"
echo ""

echo "🎉 All applications started successfully!"
echo ""
echo "📊 Application Status:"
echo "   🚀 Launcher:            http://localhost:8000 (PID: $LAUNCHER_PID)"
echo "   Authorization Server: http://localhost:8080 (PID: $AUTH_SERVER_PID)"
echo "   Default Client:       http://localhost:9090 (PID: $DEFAULT_CLIENT_PID)"
echo "   Advanced Client:      http://localhost:9091 (PID: $ADVANCED_CLIENT_PID)"
echo ""
echo "🌐 Open the launcher in your browser:"
echo "   http://localhost:8000"
echo ""
echo "📝 View logs:"
echo "   tail -f $PROJECT_ROOT/output/logs/launcher.log"
echo "   tail -f $PROJECT_ROOT/output/logs/auth-server.log"
echo "   tail -f $PROJECT_ROOT/output/logs/default-client.log"
echo "   tail -f $PROJECT_ROOT/output/logs/advanced-client.log"
echo ""
echo "🛑 To stop all applications:"
echo "   ./scripts/stop-apps.sh"
echo ""
