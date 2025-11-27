#!/bin/bash

# Get project directory and change to it
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

# Detect container runtime (podman or docker)
if command -v podman &> /dev/null; then
    CONTAINER_CMD="podman"
elif command -v docker &> /dev/null; then
    CONTAINER_CMD="docker"
else
    echo "❌ Error: Neither podman nor docker is installed"
    exit 1
fi

echo "Stopping IAM Demo services..."

# Stop and remove containers
echo "Stopping containers..."
$CONTAINER_CMD compose down

# Check if containers are stopped
if [ $? -eq 0 ]; then
    echo -e "\n✅ Services stopped successfully:"
    echo "   - Keycloak (port 8081)"
    echo "   - Mock OAuth2 Server (port 8082)"
    echo ""
    echo "💡 Tip: Data is persisted in ./output/keycloak-data/"
    echo "   To start again, run: ./start-services.sh"
else
    echo -e "\n⚠️  Error stopping services"
    echo "Try running: $CONTAINER_CMD compose down --force"
fi
