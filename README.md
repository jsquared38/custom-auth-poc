# IAM Demo - Spring Authorization Server with Keycloak

This multi-module Maven project demonstrates a Spring Authorization Server that uses Keycloak as its IDP, which in turn uses a Mock OAuth2 Server (simulating Okta) as its upstream IDP.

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
./start-services.sh
```

3. Configure Keycloak Identity Provider:
   - Go to http://keycloak:8081 (login: admin/admin)
   - Select `test_realm` from realm dropdown
   - Go to Identity Providers → Add provider → OpenID Connect v1.0
   - Set these values:
     - **Alias**: `mock-oauth2`
     - **Discovery endpoint**: `http://mock-oauth2-server:8080/default/.well-known/openid-configuration`
     - **Client ID**: `keycloak-client`
     - **Client Secret**: `secret`
     - **Default Scopes**: `openid profile email`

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

## Deploying the Keycloak Mapper

See [keycloak-mapper/README.md](keycloak-mapper/README.md) for detailed deployment instructions.

Quick steps:
1. Build the mapper: `mvn clean package -pl keycloak-mapper`
2. Copy JAR to Keycloak: `docker cp keycloak-mapper/target/keycloak-mapper-0.0.1-SNAPSHOT.jar keycloak:/opt/keycloak/providers/`
3. Rebuild Keycloak: `docker exec keycloak /opt/keycloak/bin/kc.sh build`
4. Restart: `docker-compose restart keycloak`
5. Configure the mapper in Keycloak admin console under Identity Providers → okta → Mappers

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