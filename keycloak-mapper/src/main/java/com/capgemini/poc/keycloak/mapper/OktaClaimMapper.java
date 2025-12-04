package com.capgemini.poc.keycloak.mapper;

import java.util.List;
import java.util.Map;
import org.keycloak.broker.oidc.mappers.AbstractClaimMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.models.IdentityProviderMapperModel;
import org.keycloak.models.IdentityProviderSyncMode;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.provider.ProviderConfigProperty;

/**
 * Custom Keycloak mapper for processing Okta JWT claims.
 * 
 * This mapper extracts user attributes from Okta JWT tokens and maps them to Keycloak user attributes.
 * It handles complex claims including:
 * - Basic user info (user_id, employee_number, full_name, email)
 * - Department information (department_name, department_number, abbreviation)
 * - Role assignments (group_membership array - mapped to Keycloak roles)
 * - Application groups (groups array)
 */
public class OktaClaimMapper extends AbstractClaimMapper {

    private static final String PROVIDER_ID = "okta-claim-mapper";
    private static final String AUTO_CREATE_ROLES_CONFIG = "autoCreateRoles";
    
    // Configuration keys
    private static final String USER_ID_CLAIM = "user_id";
    private static final String EMPLOYEE_NUMBER_CLAIM = "employee_number";
    private static final String FULL_NAME_CLAIM = "full_name";
    private static final String DEPARTMENT_NAME_CLAIM = "department_name";
    private static final String DEPARTMENT_NUMBER_CLAIM = "department_number";
    private static final String ABBREVIATION_CLAIM = "abbreviation";
    private static final String EMAIL_CLAIM = "email";
    private static final String ROLE_ASSIGNMENT_CLAIM = "group_membership"; // Represents role assignments
    private static final String GROUPS_CLAIM = "groups";

    @Override
    public String[] getCompatibleProviders() {
        return new String[]{"oidc", "keycloak-oidc"};
    }

    @Override
    public String getDisplayCategory() {
        return "Okta Claim Mapper";
    }

    @Override
    public String getDisplayType() {
        return "Okta JWT Claim to User Attribute";
    }

    @Override
    public String getHelpText() {
        return "Maps claims from Okta JWT to Keycloak user attributes, including user info, department, groups, and roles";
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        var autoCreateRolesProp = new ProviderConfigProperty(
            AUTO_CREATE_ROLES_CONFIG,
            "Auto-create Roles",
            "Automatically create realm roles if they don't exist when mapping from Okta",
            ProviderConfigProperty.BOOLEAN_TYPE,
            "false"
        );
        return List.of(autoCreateRolesProp);
    }

    @Override
    public void preprocessFederatedIdentity(KeycloakSession session, RealmModel realm,
                                            IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        // Claims are stored in the ID token, not in contextData directly
        // We need to extract them from the VALIDATED_ID_TOKEN or use the methods that Keycloak already parsed
        
        // Keycloak's OIDC provider already extracts standard claims and sets them on the context
        // So firstName, lastName, email, username should already be set from standard OIDC claims
        // We just need to ensure they're not overridden by our defaults
        
        // The context already has the claims parsed - just use what's there
        var email = context.getEmail();
        var username = context.getUsername();
        var firstName = context.getFirstName();
        var lastName = context.getLastName();
        
        // If firstName is still null, set a fallback
        if (firstName == null || firstName.isBlank()) {
            if (username != null && !username.isBlank()) {
                context.setFirstName(username);
            } else if (email != null && !email.isBlank()) {
                context.setFirstName(email.split("@")[0]);
            } else {
                context.setFirstName("User");
            }
        }
        
        // Ensure lastName is never null
        if (lastName == null) {
            context.setLastName("");
        }
    }

    @Override
    public void importNewUser(KeycloakSession session, RealmModel realm, UserModel user,
                               IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        // Map additional claims (NOT email/firstName/lastName - those are set in preprocessFederatedIdentity)
        mapAdditionalClaims(session, realm, user, mapperModel, context);
        
        // Mark required actions as completed to skip "Update Account Information" page
        user.removeRequiredAction(UserModel.RequiredAction.UPDATE_PROFILE);
        user.removeRequiredAction(UserModel.RequiredAction.VERIFY_EMAIL);
    }

    @Override
    public void updateBrokeredUser(KeycloakSession session, RealmModel realm, UserModel user,
                                    IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        // Update user attributes when user logs in again
        mapAdditionalClaims(session, realm, user, mapperModel, context);
        
        // Also remove required actions on update
        user.removeRequiredAction(UserModel.RequiredAction.UPDATE_PROFILE);
        user.removeRequiredAction(UserModel.RequiredAction.VERIFY_EMAIL);
    }

    @Override
    public boolean supportsSyncMode(IdentityProviderSyncMode syncMode) {
        // Support all sync modes
        return true;
    }

    @SuppressWarnings("unchecked")
    private void mapAdditionalClaims(KeycloakSession session, RealmModel realm, UserModel user, 
                           IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        System.out.println("DEBUG: mapAdditionalClaims called for user: " + user.getUsername());
        
        var autoCreateRoles = Boolean.parseBoolean(
            mapperModel.getConfig().getOrDefault(AUTO_CREATE_ROLES_CONFIG, "false")
        );
        System.out.println("DEBUG: autoCreateRoles = " + autoCreateRoles);
        
        // Extract claims from UserInfo or VALIDATED_ID_TOKEN in context data
        var contextData = context.getContextData();
        if (contextData == null) {
            System.out.println("DEBUG: contextData is null!");
            return;
        }
        
        System.out.println("DEBUG: contextData keys = " + contextData.keySet());
        
        // Try to get UserInfo first (which should have the claims as a Map)
        Map<String, Object> claims = null;
        var userInfo = contextData.get("UserInfo");
        System.out.println("DEBUG: UserInfo type = " + (userInfo != null ? userInfo.getClass().getName() : "null"));
        System.out.println("DEBUG: UserInfo value = " + userInfo);
        
        if (userInfo instanceof Map) {
            claims = (Map<String, Object>) userInfo;
            System.out.println("DEBUG: Got claims from UserInfo, keys = " + claims.keySet());
        } else if (userInfo instanceof com.fasterxml.jackson.databind.JsonNode) {
            claims = jsonNodeToMap((com.fasterxml.jackson.databind.JsonNode) userInfo);
            System.out.println("DEBUG: Got claims from UserInfo JsonNode, keys = " + claims.keySet());
        } else {
            System.out.println("DEBUG: UserInfo is not a Map or JsonNode, trying VALIDATED_ID_TOKEN");
            // Fallback: try to get from VALIDATED_ID_TOKEN
            var idToken = contextData.get("VALIDATED_ID_TOKEN");
            System.out.println("DEBUG: VALIDATED_ID_TOKEN type = " + (idToken != null ? idToken.getClass().getName() : "null"));
            if (idToken instanceof com.fasterxml.jackson.databind.JsonNode) {
                claims = jsonNodeToMap((com.fasterxml.jackson.databind.JsonNode) idToken);
                System.out.println("DEBUG: Got claims from VALIDATED_ID_TOKEN, keys = " + claims.keySet());
            }
        }
        
        if (claims == null) {
            System.out.println("DEBUG: claims is null - cannot map attributes!");
            return;
        }
        
        System.out.println("DEBUG: group_membership = " + claims.get(ROLE_ASSIGNMENT_CLAIM));
        
        // Get claim values for attributes (but don't set email/firstName/lastName on user - already done in preprocess)
        var fullName = getClaimValue(claims, FULL_NAME_CLAIM);
        var email = getClaimValue(claims, EMAIL_CLAIM);
        var userId = getClaimValue(claims, USER_ID_CLAIM);
        
        // Map basic user attributes as custom attributes (not core profile fields)
        setUserAttribute(user, USER_ID_CLAIM, userId);
        setUserAttribute(user, EMPLOYEE_NUMBER_CLAIM, getClaimValue(claims, EMPLOYEE_NUMBER_CLAIM));
        setUserAttribute(user, FULL_NAME_CLAIM, fullName);
        setUserAttribute(user, EMAIL_CLAIM, email);
        
        // Map department attributes
        setUserAttribute(user, DEPARTMENT_NAME_CLAIM, getClaimValue(claims, DEPARTMENT_NAME_CLAIM));
        setUserAttribute(user, DEPARTMENT_NUMBER_CLAIM, getClaimValue(claims, DEPARTMENT_NUMBER_CLAIM));
        setUserAttribute(user, ABBREVIATION_CLAIM, getClaimValue(claims, ABBREVIATION_CLAIM));
        
        // Map role assignments from group_membership claim
        var roleAssignment = claims.get(ROLE_ASSIGNMENT_CLAIM);
        if (roleAssignment instanceof List<?> roleList) {
            var roles = roleList.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList(); // Java 16+ toList() for immutable list
            
            System.out.println("DEBUG: Syncing roles for user " + user.getUsername() + ": " + roles);
            
            // IMPORTANT: Remove all existing realm roles first to ensure sync
            // This ensures that if roles change upstream, we remove old roles
            var currentRoles = user.getRealmRoleMappingsStream().toList();
            System.out.println("DEBUG: Current roles before sync: " + currentRoles.stream()
                .map(r -> r.getName()).toList());
            
            // Remove all existing realm roles (except default roles)
            currentRoles.forEach(role -> {
                // Don't remove default roles like "offline_access" and "uma_authorization"
                if (!role.getName().equals("offline_access") && 
                    !role.getName().equals("uma_authorization") &&
                    !role.getName().equals("default-roles-" + realm.getName())) {
                    System.out.println("DEBUG: Removing role: " + role.getName());
                    user.deleteRoleMapping(role);
                }
            });
            
            // Store as user attribute for reference
            user.setAttribute(ROLE_ASSIGNMENT_CLAIM, roles);
            
            // Map to Keycloak roles and optionally auto-create them
            roles.forEach(roleName -> {
                var role = realm.getRole(roleName);
                
                if (role == null && autoCreateRoles) {
                    // Auto-create the role if it doesn't exist
                    System.out.println("DEBUG: Auto-creating role: " + roleName);
                    role = realm.addRole(roleName);
                    role.setDescription("Auto-created from Okta claim: group_membership");
                }
                
                if (role != null) {
                    // Assign the role to the user
                    System.out.println("DEBUG: Granting role: " + roleName);
                    user.grantRole(role);
                } else {
                    System.out.println("DEBUG: Role not found and autoCreateRoles=false: " + roleName);
                }
                
                // Also store as attribute for reference
                user.setAttribute("role." + roleName, List.of("true"));
            });
            
            System.out.println("DEBUG: Roles after sync: " + user.getRealmRoleMappingsStream()
                .map(r -> r.getName()).toList());
        } else {
            System.out.println("DEBUG: No group_membership claim found or not a List");
        }
        
        // Map application groups (groups array)
        var groupsClaim = claims.get(GROUPS_CLAIM);
        if (groupsClaim instanceof List<?> groupList) {
            var groups = groupList.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList();
            user.setAttribute(GROUPS_CLAIM, groups);
        }
    }
    
    private Map<String, Object> jsonNodeToMap(com.fasterxml.jackson.databind.JsonNode node) {
        var map = new java.util.HashMap<String, Object>();
        var iterator = node.fields();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var key = entry.getKey();
            var value = entry.getValue();
            if (value.isArray()) {
                var list = new java.util.ArrayList<>();
                value.elements().forEachRemaining(item -> list.add(item.asText()));
                map.put(key, list);
            } else if (value.isTextual()) {
                map.put(key, value.asText());
            } else {
                map.put(key, value.toString());
            }
        }
        return map;
    }

    private String getClaimValue(Map<String, Object> claims, String claimName) {
        // Java 8+ Optional for null-safe operations
        return java.util.Optional.ofNullable(claims.get(claimName))
            .map(Object::toString)
            .orElse(null);
    }

    private void setUserAttribute(UserModel user, String attributeName, String value) {
        // Java 11+ isBlank() checks for null, empty, and whitespace
        java.util.Optional.ofNullable(value)
            .filter(v -> !v.isBlank())
            .ifPresent(v -> user.setSingleAttribute(attributeName, v));
    }
}
