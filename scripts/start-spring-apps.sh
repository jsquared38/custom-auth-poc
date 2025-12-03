#!/bin/bash

# Start Spring applications (Authorization Server + OAuth2 Client)
# This script only starts the Spring Boot applications, not Keycloak/Mock OAuth2
# Make sure Keycloak and Mock OAuth2 are already running via docker-compose

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "🚀 Starting Spring Applications..."
echo ""

# Create output directories
mkdir -p "$PROJECT_ROOT/output/logs"
mkdir -p "$PROJECT_ROOT/output/pids"

# Function to wait for application to start
wait_for_app() {
    local port=$1
    local app_name=$2
    local max_attempts=30
    local attempt=0
    
    echo "⏳ Waiting for $app_name (port $port) to start..."
    while ! nc -z localhost $port 2>/dev/null; do
        attempt=$((attempt + 1))
        if [ $attempt -ge $max_attempts ]; then
            echo "❌ $app_name failed to start within $(($max_attempts * 2)) seconds"
            return 1
        fi
        sleep 2
        echo -n "."
    done
    echo ""
    echo "✅ $app_name is ready!"
    return 0
}

# Start Authorization Server (default profile: keycloak)
echo "📦 Starting Authorization Server (port 8080)..."
cd "$PROJECT_ROOT"
mvn spring-boot:run -pl authorization-server \
    > "$PROJECT_ROOT/output/logs/auth-server.log" 2>&1 &
echo $! > "$PROJECT_ROOT/output/pids/auth-server.pid"
echo "   PID: $(cat $PROJECT_ROOT/output/pids/auth-server.pid)"
echo ""

# Wait for Authorization Server
if ! wait_for_app 8080 "Authorization Server"; then
    echo "❌ Failed to start Authorization Server"
    exit 1
fi
echo ""

# Start OAuth2 Client
echo "📦 Starting OAuth2 Client (port 9090)..."
mvn spring-boot:run -pl oauth2-client \
    > "$PROJECT_ROOT/output/logs/oauth2-client.log" 2>&1 &
echo $! > "$PROJECT_ROOT/output/pids/oauth2-client.pid"
echo "   PID: $(cat $PROJECT_ROOT/output/pids/oauth2-client.pid)"
echo ""

# Wait for OAuth2 Client
if ! wait_for_app 9090 "OAuth2 Client"; then
    echo "❌ Failed to start OAuth2 Client"
    exit 1
fi

echo ""
echo "🎉 All Spring applications started successfully!"
echo ""
echo "📊 Application Status:"
echo "   Authorization Server: http://localhost:8080 (PID: $(cat $PROJECT_ROOT/output/pids/auth-server.pid))"
echo "   OAuth2 Client:       http://localhost:9090 (PID: $(cat $PROJECT_ROOT/output/pids/oauth2-client.pid))"
echo ""
echo "🌐 Open the OAuth2 Client in your browser:"
echo "   http://localhost:9090"
echo ""
echo "📝 View logs:"
echo "   tail -f $PROJECT_ROOT/output/logs/auth-server.log"
echo "   tail -f $PROJECT_ROOT/output/logs/oauth2-client.log"
echo ""
echo "🛑 To stop all Spring applications:"
echo "   ./scripts/stop-spring-apps.sh"
