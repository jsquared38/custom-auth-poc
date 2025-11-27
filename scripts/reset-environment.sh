#!/bin/bash

# Reset Environment
# This script stops services and removes all data for a clean slate

set -e

echo "🔄 Resetting environment..."
echo ""

# Get script directory
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

# Stop services
"$SCRIPT_DIR/stop-services.sh"

# Remove old data
echo "🗑️  Removing old Keycloak data..."
rm -rf "$PROJECT_DIR/output/keycloak-data"
echo "✅ Data cleaned"
echo ""

echo "✨ Environment reset complete!"
echo ""
