#!/bin/bash

# Reset and Configure Keycloak
# This script stops services, cleans data, starts fresh, and configures Keycloak

set -e

echo "🔄 Resetting and configuring Keycloak environment..."
echo ""

# Get script directory
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Reset environment (stop and clean)
"$SCRIPT_DIR/reset-environment.sh"

# Start and configure
"$SCRIPT_DIR/start-and-configure.sh"
