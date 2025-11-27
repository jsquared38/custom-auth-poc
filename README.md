# IAM Demo - Spring Authorization Server with Keycloak

This multi-module Maven project demonstrates a Spring Authorization Server that uses Keycloak as its IDP, which in turn uses a Mock OAuth2 Server (simulating Okta) as its upstream IDP.

## Quick Start (Automated)

### Complete Reset and Configuration
For a complete fresh setup (stops services, cleans data, starts, and configures):
```bash
./scripts/reset-and-configure.sh
mvn spring-boot:run -pl authorization-server
```

### Individual Scripts
Reset environment only (stop and clean):
```bash
./scripts/reset-environment.sh
```

Start and configure (after reset):
```bash
./scripts/start-and-configure.sh
mvn spring-boot:run -pl authorization-server
```

Or run individual steps:
```bash
./scripts/stop-services.sh          # Stop all services
./scripts/start-services.sh         # Build mapper and start services
./scripts/configure-keycloak.sh     # Configure Keycloak via REST API
```

Visit http://localhost:8080 to test the OAuth2 flow.

## Architecture

```
Spring Authorization Server (Port 8080)
    ↓ uses as IDP
Keycloak (Port 8081) + Custom Okta Claim Mapper
    ↓ uses as IDP
Mock OAuth2 Server (Port 8082 - simulating Okta)
```

## Project Structure

This is a multi-module Maven project with the following modules:

- **authorization-server**: Spring Authorization Server with OAuth2/OIDC support
- **keycloak-mapper**: Custom Keycloak mapper for processing Okta JWT claims

## Building

Build the entire project:
```bash
mvn clean install
```

Build specific modules:
```bash
mvn clean package -pl authorization-server
mvn clean package -pl keycloak-mapper
```

## Prerequisites

1. Add to `/etc/hosts`:
```bash
sudo sh -c 'echo "127.0.0.1 keycloak" >> /etc/hosts'
```

2. Start Keycloak and Mock OAuth2 Server:
```bash
./scripts/start-services.sh
```

This script automatically:
- Builds the Keycloak mapper JAR
- Starts Keycloak and Mock OAuth2 Server containers
- Waits for services to be healthy
- Deploys the custom Okta Claim Mapper to Keycloak

3. Configure Keycloak (Automated):
```bash
./scripts/configure-keycloak.sh
```

This script automatically configures Keycloak via REST API:
- **Authentication flows**: Disables browser forms, enables IDP redirector to `mock-oauth2`
- **First broker login flow**: Disables review profile to prevent "Update Account Information" form
- **Required actions**: Disables Verify Profile
- **Identity Provider**: Creates `mock-oauth2` with proper OIDC configuration
  - Authorization URL: `http://localhost:8082/default/authorize` (browser-accessible)
  - Token/UserInfo/JWKS URLs: `http://mock-oauth2-server:8080` (container network)
  - Client ID: `keycloak-client`, Client Secret: `secret`
  - Trust Email: enabled, Sync Mode: import
- **Mapper**: Adds `okta-jwt-mapper` to the identity provider with auto-create roles enabled
- **Client**: Creates `spring-authorization-server` client
  - Client ID: `spring-authorization-server`
  - Client Secret: `we1wkhJl76HT1eQypfTTHRrY1aZCX2F9`
  - Redirect URI: `http://localhost:8080/login/oauth2/code/keycloak`
  - Standard Flow enabled (Authorization Code Grant)

**Result**: Users are automatically redirected to Mock OAuth2 server without any Keycloak forms appearing.

## Manual Configuration (Alternative)

If you prefer to configure Keycloak manually instead of using the automated script:

### Configure Keycloak Authentication Flows (CRITICAL - prevents forms from appearing):
   
   **A. Disable Keycloak Login Form (redirect directly to upstream IDP):**
   - Go to http://keycloak:8081 (login: admin/admin)
   - Select `test_realm` from realm dropdown (top left)
   - Go to **Authentication** in left sidebar
   - You'll see a list of flows - click on **browser** flow to expand it
   - In the expanded flow, find **forms** (shows "Alternative")
   - Click the three dots menu (⋮) on the **forms** row → Select **Edit**
   - Change **Requirement** to **DISABLED**
   - Click **Save**
   - Back in the browser flow, find **Identity Provider Redirector**
   - Click the three dots menu (⋮) → Select **Edit**
   - Change **Requirement** to **REQUIRED**
   - **CRITICAL**: Set **Default Identity Provider** (or **Alias**) field to `mock-oauth2` (the exact alias of your IDP)
   - Click **Save**
   - This configuration automatically redirects users to the mock-oauth2 Identity Provider without showing Keycloak's login form
   
   **B. Disable Update Profile Form (first broker login) - CRITICAL:**
   - Still in **Authentication**, find and click on **first broker login** flow to expand it
   - Find the **review profile config** execution
   - **Option 1 (Recommended)**: Click the three dots (⋮) → **Delete** to completely remove this step
   - **Option 2**: Click the three dots (⋮) → **Edit**, set **Update Profile on First Login** to **off**, then **Save**
   - This prevents the "Update Account Information" form from appearing
   
   **C. Disable Verify Profile (Required Actions) - CRITICAL:**
   - Go to **Authentication** → **Required actions** tab
   - Find **Verify Profile** in the list
   - **Uncheck the "Enabled" checkbox** to disable it
   - This prevents users from being forced to verify their profile on first login

   **CRITICAL**: After modifying the authentication flow:
   1. Delete any existing Identity Providers
   2. Delete any existing users
   3. Only THEN create a new Identity Provider - it will inherit the modified flow
   4. Test with a fresh login - the form should NOT appear

### Configure Keycloak Identity Provider:
   - Go to Identity Providers → Add provider → OpenID Connect v1.0
   - **General Settings tab**:
     - **Alias**: `mock-oauth2`
     - **Display name**: `Mock OAuth2 Server`
     - **Enabled**: ON
   - **OpenID Connect Config**:
     - **Authorization URL**: `http://localhost:8082/default/authorize`
     - **Token URL**: `http://mock-oauth2-server:8080/default/token`
     - **Logout URL**: Leave empty
     - **User Info URL**: `http://mock-oauth2-server:8080/default/userinfo`
     - **Client authentication**: Client secret sent as post
     - **Client ID**: `keycloak-client`
     - **Client Secret**: `secret`
     - **Issuer**: `http://mock-oauth2-server:8080/default`
     - **Default Scopes**: `openid profile email`
   - **Scroll down to Advanced Settings**:
     - **Validate Signatures**: OFF (required for HTTP in development)
     - **Trust Email**: ON
     - **First Login Flow**: first broker login (default)
     - **Sync Mode**: import
   - Click **Save**

### Configure the Okta Claim Mapper:
   - Go to Identity Providers → mock-oauth2 → Mappers
   - Add mapper → Select 'Okta JWT Claim to User Attribute'
   - **Name**: `okta-jwt-mapper`
   - **Auto-create Roles**: ON (automatically creates roles from `group_membership` claim)
   - Click **Save**

### Create a Client for Spring Authorization Server:
   - Go to **Clients** → **Create client**
   - Set these values:
     - **Client type**: OpenID Connect
     - **Client ID**: `spring-authorization-server` (must match application.yml)
   - Click **Next**
   - **Client authentication**: ON
   - **Standard flow**: ON (for authorization code flow)
   - **Direct access grants**: OFF (unless needed)
   - Click **Next**
   - **Valid redirect URIs**: `http://localhost:8080/login/oauth2/code/keycloak`
   - **Valid post logout redirect URIs**: `http://localhost:8080/*`
   - **Web origins**: `http://localhost:8080`
   - Click **Save**
   - Go to the **Credentials** tab
   - Set **Client secret** to: `we1wkhJl76HT1eQypfTTHRrY1aZCX2F9`
   - Click **Save**

## Running the Authorization Server

1. Navigate to the authorization-server module:
```bash
cd authorization-server
```

2. Run the Spring Boot application:
```bash
mvn spring-boot:run
```

Or run from the root:
```bash
mvn spring-boot:run -pl authorization-server
```

## Keycloak Mapper

The custom Okta Claim Mapper is automatically built and deployed by `./scripts/start-services.sh`.

The mapper is mounted as a volume in `docker-compose.yml`:
```yaml
volumes:
  - ./keycloak-mapper/target/keycloak-mapper-0.0.1-SNAPSHOT.jar:/opt/keycloak/providers/keycloak-mapper.jar:ro
```

After modifying the mapper code:
1. Rebuild: `mvn clean package -pl keycloak-mapper -DskipTests`
2. Restart Keycloak: `podman compose restart keycloak`

See [keycloak-mapper/README.md](keycloak-mapper/README.md) for detailed information about the mapper implementation.

## Testing

### Full OAuth2 Flow (Spring → Keycloak → Mock OAuth2)

1. Start the Spring Authorization Server (port 8080)

2. Initiate login via Keycloak:
```
http://localhost:8080/oauth2/authorization/keycloak
```

3. After successful login, view user info:
```
http://localhost:8080/user
```

### Direct Spring Authorization Server Test

Test the Spring Authorization Server directly (bypassing Keycloak):
```
http://localhost:8080/oauth2/authorize?response_type=code&client_id=my-client&redirect_uri=http://localhost:8080/callback&scope=openid%20profile
```

## Services

- **Keycloak**: http://keycloak:8081 (admin/admin)
- **Mock OAuth2**: http://localhost:8082
- **Spring App**: http://localhost:8080

## Endpoints

- `/` - Home page with links
- `/oauth2/authorization/keycloak` - Initiate OAuth2 login with Keycloak
- `/callback` - OAuth2 callback endpoint
- `/user` - Display authenticated user information
- `/oauth2/authorize` - Spring Authorization Server authorization endpoint

## Example Okta JWT Token Structure

The Keycloak mapper processes JWT tokens from Okta with the following structure:

```json
{
  "headers" : {
    "kid" : "xxx",
    "alg" : "RS256"
  },
  "claims" : {
    "sub" : "user@example.com",
    "iss" : "https://your-okta-domain.okta.com/oauth2/default",
    "department_name" : "Engineering",
    "abbreviation" : "ENG",
    "department_number" : "12345",
    "group_membership" : [ "acme-foo" ],
    "groups" : [ "ApplicationName--app-view" ],
    "uid" : "unique-user-id",
    "full_name" : "John Doe",
    "user_id" : "jdoe",
    "employee_number" : "98765",
    "email" : "jdoe@example.com"
  }
}
```

**Key Claims:**
- `group_membership`: Array of role assignments that map to Keycloak roles (can be auto-created)
- `groups`: Array of application group memberships
- `department_*`: Department information (name, number, abbreviation)
- User attributes: `user_id`, `employee_number`, `full_name`, `email`

The custom Keycloak mapper extracts these claims and:
1. Maps them to Keycloak user attributes
2. Optionally auto-creates roles from `group_membership` claims
3. Assigns roles to the user in Keycloak