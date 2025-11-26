package com.capgemini.poc.keycloak.mapper;

import org.keycloak.broker.oidc.mappers.AbstractClaimMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.models.*;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Custom Keycloak mapper for processing Okta JWT claims.
 * 
 * This mapper extracts user attributes from Okta JWT tokens and maps them to Keycloak user attributes.
 * It handles complex claims including:
 * - Basic user info (user_id, employee_number, full_name, email)
 * - Department information (department_name, department_number, abbreviation)
 * - Group memberships (group_membership array)
 * - Application roles (groups array)
 */
public class OktaClaimMapper extends AbstractClaimMapper {

    public static final String PROVIDER_ID = "okta-claim-mapper";
    
    // Configuration keys
    private static final String USER_ID_CLAIM = "user_id";
    private static final String EMPLOYEE_NUMBER_CLAIM = "employee_number";
    private static final String FULL_NAME_CLAIM = "full_name";
    private static final String DEPARTMENT_NAME_CLAIM = "department_name";
    private static final String DEPARTMENT_NUMBER_CLAIM = "department_number";
    private static final String ABBREVIATION_CLAIM = "abbreviation";
    private static final String EMAIL_CLAIM = "email";
    private static final String GROUP_MEMBERSHIP_CLAIM = "group_membership";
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
        List<ProviderConfigProperty> properties = new ArrayList<>();
        
        // Add configuration for each claim if needed
        // For now, we'll use hardcoded claim names
        
        return properties;
    }

    @Override
    public void importNewUser(KeycloakSession session, RealmModel realm, UserModel user,
                               IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        // Map claims when a new user is created from Okta
        mapClaims(user, context);
    }

    @Override
    public void updateBrokeredUser(KeycloakSession session, RealmModel realm, UserModel user,
                                    IdentityProviderMapperModel mapperModel, BrokeredIdentityContext context) {
        // Update user attributes when user logs in again
        mapClaims(user, context);
    }

    @SuppressWarnings("unchecked")
    private void mapClaims(UserModel user, BrokeredIdentityContext context) {
        Map<String, Object> claims = context.getContextData();
        
        // Map basic user attributes
        setUserAttribute(user, USER_ID_CLAIM, getClaimValue(claims, USER_ID_CLAIM));
        setUserAttribute(user, EMPLOYEE_NUMBER_CLAIM, getClaimValue(claims, EMPLOYEE_NUMBER_CLAIM));
        setUserAttribute(user, FULL_NAME_CLAIM, getClaimValue(claims, FULL_NAME_CLAIM));
        setUserAttribute(user, EMAIL_CLAIM, getClaimValue(claims, EMAIL_CLAIM));
        
        // Map department attributes
        setUserAttribute(user, DEPARTMENT_NAME_CLAIM, getClaimValue(claims, DEPARTMENT_NAME_CLAIM));
        setUserAttribute(user, DEPARTMENT_NUMBER_CLAIM, getClaimValue(claims, DEPARTMENT_NUMBER_CLAIM));
        setUserAttribute(user, ABBREVIATION_CLAIM, getClaimValue(claims, ABBREVIATION_CLAIM));
        
        // Map group membership (array)
        Object groupMembership = claims.get(GROUP_MEMBERSHIP_CLAIM);
        if (groupMembership instanceof List) {
            List<String> groups = (List<String>) groupMembership;
            user.setAttribute(GROUP_MEMBERSHIP_CLAIM, groups);
        }
        
        // Map application roles (groups array)
        Object rolesObject = claims.get(GROUPS_CLAIM);
        if (rolesObject instanceof List) {
            List<String> roles = (List<String>) rolesObject;
            user.setAttribute(GROUPS_CLAIM, roles);
            
            // Optionally add roles to Keycloak role mappings
            // This would require additional logic to create/assign roles
        }
    }

    private String getClaimValue(Map<String, Object> claims, String claimName) {
        Object value = claims.get(claimName);
        return value != null ? value.toString() : null;
    }

    private void setUserAttribute(UserModel user, String attributeName, String value) {
        if (value != null && !value.isEmpty()) {
            user.setSingleAttribute(attributeName, value);
        }
    }
}
