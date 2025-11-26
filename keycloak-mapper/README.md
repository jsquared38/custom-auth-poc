# Keycloak Mapper Module

This module provides a custom Keycloak Identity Provider Mapper for processing Okta JWT claims.

## Overview

The `OktaClaimMapper` extracts user attributes from Okta JWT tokens and maps them to Keycloak user attributes. It handles:

- **Basic user info**: user_id, employee_number, full_name, email
- **Department information**: department_name, department_number, abbreviation
- **Group memberships**: group_membership (array)
- **Application roles**: groups (array)

## Building

Build the JAR file:

```bash
mvn clean package -pl keycloak-mapper
```

The compiled JAR will be in `keycloak-mapper/target/keycloak-mapper-0.0.1-SNAPSHOT.jar`

## Deploying to Keycloak

### Option 1: Docker Volume Mount

1. Build the mapper JAR
2. Mount it to Keycloak's providers directory in docker-compose.yml:

```yaml
keycloak:
  volumes:
    - ./keycloak-mapper/target/keycloak-mapper-0.0.1-SNAPSHOT.jar:/opt/keycloak/providers/keycloak-mapper.jar
```

3. Restart Keycloak: `docker-compose restart keycloak`

### Option 2: Copy to Running Container

```bash
docker cp keycloak-mapper/target/keycloak-mapper-0.0.1-SNAPSHOT.jar keycloak:/opt/keycloak/providers/
docker exec keycloak /opt/keycloak/bin/kc.sh build
docker-compose restart keycloak
```

## Configuring in Keycloak

1. Go to **Identity Providers** → **okta** (or your Okta IDP)
2. Navigate to **Mappers** tab
3. Click **Add mapper**
4. Select **Okta JWT Claim to User Attribute** from the mapper type dropdown
5. Save the configuration

The mapper will automatically extract all configured claims from Okta JWT tokens and store them as Keycloak user attributes.

## Verification

After a user logs in via Okta:

1. Go to **Users** in Keycloak admin console
2. Select the user
3. Check the **Attributes** tab
4. Verify that claims like `employee_number`, `department_name`, `group_membership`, etc. are populated

## Development Notes

- The mapper uses Keycloak SPI (Service Provider Interface)
- `@AutoService` annotation ensures automatic registration
- All Keycloak dependencies are marked as `provided` scope since they're available in the Keycloak runtime
- Claims are mapped during both user creation (`importNewUser`) and login (`updateBrokeredUser`)
