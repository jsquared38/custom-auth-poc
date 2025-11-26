#!/bin/bash

# Check if keycloak is in /etc/hosts
if ! grep -q "keycloak" /etc/hosts; then
    echo "⚠️  Please add this line to your /etc/hosts file:"
    echo "127.0.0.1 keycloak"
    echo ""
    echo "Run: sudo sh -c 'echo \"127.0.0.1 keycloak\" >> /etc/hosts'"
    echo ""
    read -p "Press Enter once you've added it..."
fi

# Stop any running containers
echo "Stopping existing containers..."
podman compose down 2>/dev/null || true

# Start services
echo "Starting services..."
podman compose up -d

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
echo "- Mock OAuth2: http://localhost:8082"
echo "- Spring App should be started separately on port 8080"

echo -e "\n📝 To configure Keycloak Identity Provider:"
echo "1. Go to http://keycloak:8081 and login as admin/admin"
echo "2. Select 'test_realm' from the realm dropdown"
echo "3. Go to Identity Providers -> Add provider... -> OpenID Connect v1.0"
echo "4. Set these values:"
echo "   - Alias: mock-oauth2"
echo "   - Discovery endpoint: http://mock-oauth2-server:8080/default/.well-known/openid-configuration"
echo "   - Client ID: keycloak-client"
echo "   - Client Secret: secret"
echo "   - Default Scopes: openid profile email"
echo ""
echo "🔑 Keycloak uses hostname 'keycloak' which works both:"
echo "   - Between containers via Docker network"
echo "   - From your browser via /etc/hosts mapping to localhost"
