#!/bin/bash

# Stop Spring applications (Authorization Server + OAuth2 Client)

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "🛑 Stopping Spring Applications..."
echo ""

# Function to stop application
stop_app() {
    local pid_file=$1
    local app_name=$2
    local port=$3
    
    if [ -f "$pid_file" ]; then
        local pid=$(cat "$pid_file")
        if ps -p $pid > /dev/null 2>&1; then
            echo "Stopping $app_name (PID: $pid)..."
            kill $pid 2>/dev/null
            
            # Wait for process to stop
            local count=0
            while ps -p $pid > /dev/null 2>&1 && [ $count -lt 10 ]; do
                sleep 1
                count=$((count + 1))
            done
            
            if ps -p $pid > /dev/null 2>&1; then
                echo "Force stopping $app_name..."
                kill -9 $pid 2>/dev/null
            fi
            
            echo "✅ $app_name stopped"
        fi
        rm -f "$pid_file"
    fi
    
    # Check if port is still in use and kill the process
    if [ -n "$port" ]; then
        local port_pid=$(lsof -ti:$port 2>/dev/null)
        if [ -n "$port_pid" ]; then
            echo "Found process on port $port (PID: $port_pid), killing..."
            kill -9 $port_pid 2>/dev/null
        fi
    fi
}

# Stop OAuth2 Client
stop_app "$PROJECT_ROOT/output/pids/oauth2-client.pid" "OAuth2 Client" 9090

# Stop Authorization Server
stop_app "$PROJECT_ROOT/output/pids/auth-server.pid" "Authorization Server" 8080

echo ""
echo "🎉 All Spring applications stopped!"
