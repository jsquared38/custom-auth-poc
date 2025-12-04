#!/bin/bash

# Stop Applications Script
# This script stops all three Spring Boot applications

set -e

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "🛑 Stopping IAM Demo Applications..."
echo ""

# Function to stop application by PID file
stop_app() {
    local pid_file=$1
    local app_name=$2
    
    if [ -f "$pid_file" ]; then
        local pid=$(cat "$pid_file")
        if ps -p $pid > /dev/null 2>&1; then
            echo "Stopping $app_name (PID: $pid)..."
            kill $pid 2>/dev/null || true
            sleep 2
            
            # Force kill if still running
            if ps -p $pid > /dev/null 2>&1; then
                echo "Force stopping $app_name..."
                kill -9 $pid 2>/dev/null || true
            fi
            echo "✅ $app_name stopped"
        else
            echo "⚠️  $app_name was not running (PID: $pid)"
        fi
        rm -f "$pid_file"
    else
        echo "ℹ️  No PID file found for $app_name"
    fi
}

# Stop all applications
stop_app "$PROJECT_ROOT/output/launcher.pid" "Launcher"
stop_app "$PROJECT_ROOT/output/auth-server.pid" "Authorization Server"
stop_app "$PROJECT_ROOT/output/default-client.pid" "Default Client"
stop_app "$PROJECT_ROOT/output/advanced-client.pid" "Advanced Client"

# Also try to kill by port as backup
echo ""
echo "🔍 Checking for any remaining processes on ports..."

for port in 8000 8080 9090 9091; do
    pid=$(lsof -ti:$port 2>/dev/null || true)
    if [ -n "$pid" ]; then
        echo "Found process on port $port (PID: $pid), killing..."
        kill -9 $pid 2>/dev/null || true
    fi
done

echo ""
echo "🎉 All applications stopped!"
echo ""
