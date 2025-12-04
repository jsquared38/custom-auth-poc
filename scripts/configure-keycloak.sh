#!/bin/bash

# Keycloak Configuration Script
# This script automates the Keycloak setup for the IAM Demo project

set -e

KEYCLOAK_URL="http://keycloak:8081"
REALM="test_realm"
ADMIN_USER="admin"
ADMIN_PASS="admin"

echo "🔧 Configuring Keycloak for IAM Demo..."
echo ""

# Wait for Keycloak to be ready
echo "⏳ Waiting for Keycloak to be ready..."
until curl -sf "${KEYCLOAK_URL}/realms/master" > /dev/null 2>&1; do
    echo -n "."
    sleep 2
done
echo ""
echo "✅ Keycloak is ready!"
echo ""

# Get admin access token
echo "🔑 Getting admin access token..."
TOKEN=$(curl -sf -X POST "${KEYCLOAK_URL}/realms/master/protocol/openid-connect/token" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -d "username=${ADMIN_USER}" \
    -d "password=${ADMIN_PASS}" \
    -d "grant_type=password" \
    -d "client_id=admin-cli" | jq -r '.access_token')

if [ -z "$TOKEN" ] || [ "$TOKEN" = "null" ]; then
    echo "❌ Failed to get admin token"
    exit 1
fi
echo "✅ Got admin token"
echo ""

# Create test_realm if it doesn't exist
echo "📦 Checking if realm '${REALM}' exists..."
REALM_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}" \
    -H "Authorization: Bearer ${TOKEN}" \
    -o /dev/null -w "%{http_code}")

if [ "$REALM_EXISTS" = "404" ]; then
    echo "Creating realm '${REALM}'..."
    REALM_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "realm": "'"${REALM}"'",
            "enabled": true,
            "displayName": "Test Realm"
        }')
    REALM_HTTP_CODE=$(echo "$REALM_RESPONSE" | tail -n1)
    if [ "$REALM_HTTP_CODE" != "201" ]; then
        echo "❌ Failed to create realm (HTTP $REALM_HTTP_CODE)"
        echo "$REALM_RESPONSE" | head -n-1
        exit 1
    fi
    echo "✅ Realm created"
else
    echo "✅ Realm already exists (HTTP $REALM_EXISTS)"
fi
echo ""

# Configure browser authentication flow
echo "🔐 Configuring browser authentication flow..."

# Get executions for browser flow
EXECUTIONS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/flows/browser/executions" \
    -H "Authorization: Bearer ${TOKEN}")

# Disable forms execution (it's a sub-flow, not a single execution)
FORMS_EXEC_ID=$(echo "$EXECUTIONS" | jq -r '.[] | select(.displayName=="forms" and .authenticationFlow==true) | .id')
if [ -n "$FORMS_EXEC_ID" ] && [ "$FORMS_EXEC_ID" != "null" ]; then
    echo "  - Disabling 'forms' sub-flow..."
    FORMS_UPDATE=$(curl -s -w "\n%{http_code}" -X PUT "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/flows/browser/executions" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "id": "'"${FORMS_EXEC_ID}"'",
            "requirement": "DISABLED"
        }')
    FORMS_CODE=$(echo "$FORMS_UPDATE" | tail -n1)
    if [ "$FORMS_CODE" = "204" ] || [ "$FORMS_CODE" = "202" ]; then
        echo "  ✅ Forms disabled"
    else
        echo "  ⚠️  Could not disable forms (HTTP $FORMS_CODE)"
    fi
fi

# Enable Identity Provider Redirector and set to REQUIRED
IDP_REDIR_EXEC_ID=$(echo "$EXECUTIONS" | jq -r '.[] | select(.providerId=="identity-provider-redirector") | .id')
if [ -n "$IDP_REDIR_EXEC_ID" ] && [ "$IDP_REDIR_EXEC_ID" != "null" ]; then
    echo "  - Setting Identity Provider Redirector to REQUIRED..."
    IDP_UPDATE=$(curl -s -w "\n%{http_code}" -X PUT "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/flows/browser/executions" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "id": "'"${IDP_REDIR_EXEC_ID}"'",
            "requirement": "REQUIRED"
        }')
    IDP_CODE=$(echo "$IDP_UPDATE" | tail -n1)
    if [ "$IDP_CODE" = "204" ] || [ "$IDP_CODE" = "202" ]; then
        echo "  ✅ Identity Provider Redirector set to REQUIRED"
    else
        echo "  ⚠️  Could not configure IDP redirector (HTTP $IDP_CODE)"
    fi
    
    # Create config for Identity Provider Redirector with default provider
    echo "  - Setting default provider to 'mock-oauth2'..."
    CONFIG_CREATE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/executions/${IDP_REDIR_EXEC_ID}/config" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "alias": "auto-redirect-to-mock-oauth2",
            "config": {
                "defaultProvider": "mock-oauth2"
            }
        }')
    CONFIG_CODE=$(echo "$CONFIG_CREATE" | tail -n1)
    if [ "$CONFIG_CODE" = "201" ] || [ "$CONFIG_CODE" = "409" ]; then
        echo "  ✅ Default provider configured"
    else
        echo "  ℹ️  Will set default provider after IDP is created (HTTP $CONFIG_CODE)"
    fi
fi
echo "✅ Browser flow configured"
echo ""

# Configure first broker login flow
echo "🔐 Configuring first broker login flow..."
FBL_EXECUTIONS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/flows/first%20broker%20login/executions" \
    -H "Authorization: Bearer ${TOKEN}")

# Disable Review Profile execution
REVIEW_PROFILE_EXEC_ID=$(echo "$FBL_EXECUTIONS" | jq -r '.[] | select(.providerId=="idp-review-profile") | .id')
if [ -n "$REVIEW_PROFILE_EXEC_ID" ] && [ "$REVIEW_PROFILE_EXEC_ID" != "null" ]; then
    echo "  - Disabling 'Review Profile'..."
    REVIEW_UPDATE=$(curl -s -w "\n%{http_code}" -X PUT "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/flows/first%20broker%20login/executions" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "id": "'"${REVIEW_PROFILE_EXEC_ID}"'",
            "requirement": "DISABLED"
        }')
    REVIEW_CODE=$(echo "$REVIEW_UPDATE" | tail -n1)
    if [ "$REVIEW_CODE" = "204" ] || [ "$REVIEW_CODE" = "202" ]; then
        echo "  ✅ Review Profile disabled"
    else
        echo "  ⚠️  Could not disable Review Profile (HTTP $REVIEW_CODE)"
    fi
fi
echo "✅ First broker login flow configured"
echo ""

# Disable Verify Profile required action
echo "🔐 Disabling required actions..."
VERIFY_PROFILE=$(curl -sf -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/required-actions/VERIFY_PROFILE" \
    -H "Authorization: Bearer ${TOKEN}")

if [ -n "$VERIFY_PROFILE" ]; then
    curl -sf -X PUT "${KEYCLOAK_URL}/admin/realms/${REALM}/authentication/required-actions/VERIFY_PROFILE" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "alias": "VERIFY_PROFILE",
            "name": "Verify Profile",
            "providerId": "VERIFY_PROFILE",
            "enabled": false,
            "defaultAction": false,
            "priority": 50
        }' || echo "  ⚠️  Could not disable Verify Profile"
fi
echo "✅ Required actions configured"
echo ""

# Create Identity Provider (mock-oauth2)
echo "🌐 Creating Identity Provider 'mock-oauth2'..."
IDP_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/identity-provider/instances/mock-oauth2" \
    -H "Authorization: Bearer ${TOKEN}" \
    -o /dev/null -w "%{http_code}")

if [ "$IDP_EXISTS" = "404" ]; then
    IDP_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/identity-provider/instances" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "alias": "mock-oauth2",
            "displayName": "Mock OAuth2 Server",
            "providerId": "oidc",
            "enabled": true,
            "trustEmail": true,
            "firstBrokerLoginFlowAlias": "first broker login",
            "config": {
                "clientId": "keycloak-client",
                "clientSecret": "secret",
                "authorizationUrl": "http://localhost:8082/default/authorize",
                "tokenUrl": "http://mock-oauth2-server:8080/default/token",
                "userInfoUrl": "http://mock-oauth2-server:8080/default/userinfo",
                "jwksUrl": "http://mock-oauth2-server:8080/default/jwks",
                "issuer": "http://mock-oauth2-server:8080/default",
                "useJwksUrl": "true",
                "validateSignature": "false",
                "syncMode": "IMPORT",
                "clientAuthMethod": "client_secret_post",
                "defaultScope": "openid profile email",
                "disableUserInfo": "false"
            }
        }')
    IDP_HTTP_CODE=$(echo "$IDP_RESPONSE" | tail -n1)
    if [ "$IDP_HTTP_CODE" != "201" ]; then
        echo "❌ Failed to create Identity Provider (HTTP $IDP_HTTP_CODE)"
        IDP_ERROR=$(echo "$IDP_RESPONSE" | sed '$d')
        echo "$IDP_ERROR"
        exit 1
    fi
    echo "✅ Identity Provider created"
else
    echo "✅ Identity Provider already exists (HTTP $IDP_EXISTS)"
fi

# Add Okta Claim Mapper to the Identity Provider
echo "🗺️  Adding Okta Claim Mapper to Identity Provider..."
MAPPER_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/identity-provider/instances/mock-oauth2/mappers" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[] | select(.name=="okta-jwt-mapper") | .id')

if [ -z "$MAPPER_EXISTS" ] || [ "$MAPPER_EXISTS" = "null" ]; then
    MAPPER_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/identity-provider/instances/mock-oauth2/mappers" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "name": "okta-jwt-mapper",
            "identityProviderAlias": "mock-oauth2",
            "identityProviderMapper": "okta-claim-mapper",
            "config": {
                "autoCreateRoles": "true"
            }
        }')
    MAPPER_HTTP_CODE=$(echo "$MAPPER_RESPONSE" | tail -n1)
    if [ "$MAPPER_HTTP_CODE" != "201" ]; then
        echo "  ⚠️  Could not add Okta Claim Mapper (HTTP $MAPPER_HTTP_CODE)"
        MAPPER_ERROR=$(echo "$MAPPER_RESPONSE" | sed '$d')
        echo "  $MAPPER_ERROR"
    else
        echo "  ✅ Okta Claim Mapper added"
    fi
else
    echo "  ✅ Okta Claim Mapper already exists"
fi
echo ""

# Create spring-authorization-server client
echo "👤 Creating client 'spring-authorization-server'..."
CLIENT_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/clients?clientId=spring-authorization-server" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[0].id')

if [ -z "$CLIENT_EXISTS" ] || [ "$CLIENT_EXISTS" = "null" ]; then
    CLIENT_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/clients" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "clientId": "spring-authorization-server",
            "name": "Spring Authorization Server Client",
            "enabled": true,
            "clientAuthenticatorType": "client-secret",
            "secret": "we1wkhJl76HT1eQypfTTHRrY1aZCX2F9",
            "redirectUris": ["http://localhost:8080/login/oauth2/code/keycloak", "http://localhost:8080/*"],
            "webOrigins": ["http://localhost:8080"],
            "attributes": {
                "post.logout.redirect.uris": "http://localhost:8080/*"
            },
            "standardFlowEnabled": true,
            "directAccessGrantsEnabled": false,
            "publicClient": false,
            "protocol": "openid-connect"
        }')
    CLIENT_HTTP_CODE=$(echo "$CLIENT_RESPONSE" | tail -n1)
    if [ "$CLIENT_HTTP_CODE" != "201" ]; then
        echo "❌ Failed to create client (HTTP $CLIENT_HTTP_CODE)"
        echo "$CLIENT_RESPONSE" | head -n-1
        exit 1
    fi
    echo "✅ Client 'spring-authorization-server' created"
else
    echo "✅ Client 'spring-authorization-server' already exists"
fi
echo ""

# Get the client's internal ID
echo "🔍 Getting client internal ID..."
CLIENT_ID=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/clients?clientId=spring-authorization-server" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[0].id')

if [ -z "$CLIENT_ID" ] || [ "$CLIENT_ID" = "null" ]; then
    echo "❌ Failed to get client ID"
    exit 1
fi
echo "✅ Got client ID: $CLIENT_ID"
echo ""

# Add protocol mappers for roles
echo "🗺️  Adding protocol mappers for roles..."

# Mapper 1: Realm Roles to 'roles' claim
echo "  Adding realm roles mapper..."
ROLES_MAPPER_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[] | select(.name=="realm-roles") | .id')

if [ -z "$ROLES_MAPPER_EXISTS" ] || [ "$ROLES_MAPPER_EXISTS" = "null" ]; then
    ROLES_MAPPER_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "name": "realm-roles",
            "protocol": "openid-connect",
            "protocolMapper": "oidc-usermodel-realm-role-mapper",
            "config": {
                "claim.name": "roles",
                "jsonType.label": "String",
                "multivalued": "true",
                "access.token.claim": "true",
                "id.token.claim": "true",
                "userinfo.token.claim": "true"
            }
        }')
    ROLES_MAPPER_HTTP_CODE=$(echo "$ROLES_MAPPER_RESPONSE" | tail -n1)
    if [ "$ROLES_MAPPER_HTTP_CODE" != "201" ]; then
        echo "    ⚠️  Could not add realm roles mapper (HTTP $ROLES_MAPPER_HTTP_CODE)"
    else
        echo "    ✅ Realm roles mapper added"
    fi
else
    echo "    ✅ Realm roles mapper already exists"
fi

# Mapper 2: Realm Roles to 'realm_access.roles' claim (standard Keycloak format)
echo "  Adding realm_access mapper..."
REALM_ACCESS_MAPPER_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[] | select(.name=="realm-access-roles") | .id')

if [ -z "$REALM_ACCESS_MAPPER_EXISTS" ] || [ "$REALM_ACCESS_MAPPER_EXISTS" = "null" ]; then
    REALM_ACCESS_MAPPER_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "name": "realm-access-roles",
            "protocol": "openid-connect",
            "protocolMapper": "oidc-usermodel-realm-role-mapper",
            "config": {
                "claim.name": "realm_access.roles",
                "jsonType.label": "String",
                "multivalued": "true",
                "access.token.claim": "true",
                "id.token.claim": "true",
                "userinfo.token.claim": "true"
            }
        }')
    REALM_ACCESS_MAPPER_HTTP_CODE=$(echo "$REALM_ACCESS_MAPPER_RESPONSE" | tail -n1)
    if [ "$REALM_ACCESS_MAPPER_HTTP_CODE" != "201" ]; then
        echo "    ⚠️  Could not add realm_access mapper (HTTP $REALM_ACCESS_MAPPER_HTTP_CODE)"
    else
        echo "    ✅ Realm_access mapper added"
    fi
else
    echo "    ✅ Realm_access mapper already exists"
fi

# Mapper 3: group_membership mapper for compatibility
echo "  Adding group_membership mapper..."
GROUP_MAPPER_EXISTS=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
    -H "Authorization: Bearer ${TOKEN}" | jq -r '.[] | select(.name=="group-membership") | .id')

if [ -z "$GROUP_MAPPER_EXISTS" ] || [ "$GROUP_MAPPER_EXISTS" = "null" ]; then
    GROUP_MAPPER_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST "${KEYCLOAK_URL}/admin/realms/${REALM}/clients/${CLIENT_ID}/protocol-mappers/models" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Content-Type: application/json" \
        -d '{
            "name": "group-membership",
            "protocol": "openid-connect",
            "protocolMapper": "oidc-usermodel-realm-role-mapper",
            "config": {
                "claim.name": "group_membership",
                "jsonType.label": "String",
                "multivalued": "true",
                "access.token.claim": "true",
                "id.token.claim": "true",
                "userinfo.token.claim": "true"
            }
        }')
    GROUP_MAPPER_HTTP_CODE=$(echo "$GROUP_MAPPER_RESPONSE" | tail -n1)
    if [ "$GROUP_MAPPER_HTTP_CODE" != "201" ]; then
        echo "    ⚠️  Could not add group_membership mapper (HTTP $GROUP_MAPPER_HTTP_CODE)"
    else
        echo "    ✅ Group_membership mapper added"
    fi
else
    echo "    ✅ Group_membership mapper already exists"
fi
echo ""

echo "🎉 Keycloak configuration complete!"
echo ""
echo "📝 Next steps:"
echo "1. Start your Spring Authorization Server: mvn spring-boot:run -pl authorization-server"
echo "2. Test the OAuth2 flow at http://localhost:8080"
echo ""
