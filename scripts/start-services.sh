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
    echo "Please install podman or docker to continue"
    exit 1
fi

echo "Using container runtime: $CONTAINER_CMD"

# Check if keycloak is in /etc/hosts
if ! grep -q "keycloak" /etc/hosts; then
    echo "⚠️  Please add this line to your /etc/hosts file:"
    echo "127.0.0.1 keycloak"
    echo ""
    echo "Run: sudo sh -c 'echo \"127.0.0.1 keycloak\" >> /etc/hosts'"
    echo ""
    read -p "Press Enter once you've added it..."
fi

# Build the Keycloak mapper
echo "🔨 Building Keycloak mapper..."
mvn clean package -pl keycloak-mapper -DskipTests

if [ $? -ne 0 ]; then
    echo "❌ Failed to build Keycloak mapper"
    exit 1
fi

echo "✅ Keycloak mapper built successfully"

# Stop any running containers
echo "Stopping existing containers..."
$CONTAINER_CMD compose down 2>/dev/null || true

# Start services
echo "Starting services..."
$CONTAINER_CMD compose up -d

# Wait for services to be ready
echo "Waiting for services to start..."
sleep 5

# Check Keycloak
echo "Checking Keycloak..."
until curl -s http://keycloak:8081/health/ready > /dev/null 2>&1; do
  sleep 2
  echo -n "."
done
echo -e "\nKeycloak is ready!"

# Check Mock OAuth2 server
echo "Checking Mock OAuth2 server..."
until curl -s http://localhost:8082/default/.well-known/openid-configuration > /dev/null 2>&1; do
  sleep 2
  echo -n "."
done
echo -e "\nMock OAuth2 server is ready!"

echo -e "\n✅ All services are running:"
echo "- Keycloak: http://keycloak:8081 (admin/admin)"
echo "  - Custom Okta Claim Mapper deployed"
echo "- Mock OAuth2: http://localhost:8082"
echo "- Spring App should be started separately on port 8080"

echo -e "\n📝 To configure Keycloak Identity Provider:"
echo "1. Go to http://keycloak:8081 and login as admin/admin"
echo "2. Select 'test_realm' from the realm dropdown"
echo "3. Go to Identity Providers -> Add provider... -> OpenID Connect v1.0"
echo "4. Set these values:"
echo "   - Alias: mock-oauth2"
echo "   - Discovery endpoint: http://mock-oauth2-server:8080/default/.well-known/openid-configuration"
echo "   - Client Secret: secret"
echo "   - Default Scopes: openid profile email"
echo ""
echo "5. Configure the Okta Claim Mapper:"
echo "   - Go to Identity Providers -> mock-oauth2 -> Mappers"
echo "   - Add mapper -> Select 'Okta JWT Claim to User Attribute'"
echo "   - Enable 'Auto-create Roles' if you want automatic role creation"
echo ""
echo "🔑 Keycloak uses hostname 'keycloak' which works both:"
echo "   - Between containers via Docker network"
echo "   - From your browser via /etc/hosts mapping to localhost"
echo "   - From your browser via /etc/hosts mapping to localhost"
