#!/bin/bash

# Start and Configure
# This script starts services and configures Keycloak

set -e

echo "🚀 Starting and configuring environment..."
echo ""

# Get script directory
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Start services
"$SCRIPT_DIR/start-services.sh"

# Configure Keycloak
"$SCRIPT_DIR/configure-keycloak.sh"

echo ""
echo "✨ Environment is ready!"
echo ""
