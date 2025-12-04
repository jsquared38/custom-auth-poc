package com.capgemini.poc.server.authorization.config;

import com.capgemini.poc.server.authorization.policy.PolicyDecision;
import com.capgemini.poc.server.authorization.policy.PolicyService;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Customizes JWT tokens issued by Spring Authorization Server to mirror
 * claims from the upstream Identity Provider (Keycloak).
 * 
 * This implementation is fully dynamic - it copies ALL claims from the upstream
 * IDP tokens without hardcoding specific claim names. This ensures that if the
 * upstream IDP changes its token structure, no code changes are needed here.
 * 
 * Only standard JWT infrastructure claims (iss, aud, exp, iat, etc.) are 
 * excluded as they are managed by Spring Authorization Server itself.
 */
// todo: not working as as expected - needs further investigation (not copying all claims)
@Component
public class TokenCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

    private final PolicyService policyService;
    
    public TokenCustomizer(PolicyService policyService) {
        this.policyService = policyService;
    }

    // Claims that are managed by Spring Authorization Server and should not be copied
    private static final Set<String> RESERVED_CLAIMS = Set.of(
        "iss",  // Issuer - set by SAS
        "aud",  // Audience - set by SAS  
        "exp",  // Expiration - set by SAS (also causes serialization issues with Instant)
        "iat",  // Issued at - set by SAS (also causes serialization issues with Instant)
        "nbf",  // Not before - set by SAS (also causes serialization issues with Instant)
        "jti",  // JWT ID - set by SAS
        "azp",  // Authorized party - set by SAS
        "nonce", // Nonce - managed by SAS
        "issuedAt", // Spring's Instant field
        "expiresAt", // Spring's Instant field
        "notBefore",  // Spring's Instant field
        "authenticatedAt" // Spring's Instant field
    );

    @Override
    public void customize(JwtEncodingContext context) {
        Authentication principal = context.getPrincipal();
        
        // Only customize if the principal is authenticated via OAuth2/OIDC
        if (!(principal instanceof OAuth2AuthenticationToken oauth2Token)) {
            return;
        }

        OAuth2User oauth2User = oauth2Token.getPrincipal();
        
        if (oauth2User instanceof OidcUser oidcUser) {
            // For OIDC users, combine ID token claims AND user attributes
            // ID token has standard OIDC claims, but user attributes may have additional custom claims
            Map<String, Object> upstreamClaims = new java.util.HashMap<>(oidcUser.getIdToken().getClaims());
            
            // Add any additional attributes from the UserInfo endpoint that aren't in the ID token
            Map<String, Object> userAttributes = oidcUser.getAttributes();
            userAttributes.forEach((key, value) -> {
                if (!upstreamClaims.containsKey(key)) {
                    upstreamClaims.put(key, value);
                }
            });
            
            // Handle Keycloak's realm_access.roles structure
            // Extract roles from realm_access and add them as top-level claims
            Object realmAccess = upstreamClaims.get("realm_access");
            if (realmAccess instanceof Map<?, ?> realmAccessMap) {
                Object roles = realmAccessMap.get("roles");
                if (roles != null) {
                    // Add roles as both "roles" and "group_membership" for compatibility
                    upstreamClaims.put("roles", roles);
                    upstreamClaims.put("group_membership", roles);
                }
            }
            
            // Remove realm_access from claims as we've already extracted what we need
            upstreamClaims.remove("realm_access");
            
            System.out.println("DEBUG: TokenCustomizer - User: " + oidcUser.getName());
            System.out.println("DEBUG: TokenCustomizer - ID Token claims: " + oidcUser.getIdToken().getClaims().keySet());
            System.out.println("DEBUG: TokenCustomizer - User attributes: " + userAttributes.keySet());
            System.out.println("DEBUG: TokenCustomizer - Combined claims: " + upstreamClaims.keySet());
            System.out.println("DEBUG: TokenCustomizer - realm_access: " + upstreamClaims.get("realm_access"));
            System.out.println("DEBUG: TokenCustomizer - group_membership: " + upstreamClaims.get("group_membership"));
            System.out.println("DEBUG: TokenCustomizer - roles: " + upstreamClaims.get("roles"));
            System.out.println("DEBUG: TokenCustomizer - groups: " + upstreamClaims.get("groups"));
            
            // POST-AUTH POLICY CHECK - evaluate after successful authentication
            String username = oidcUser.getPreferredUsername() != null ? 
                oidcUser.getPreferredUsername() : oidcUser.getName();
            
            @SuppressWarnings("unchecked")
            List<String> roles = upstreamClaims.get("roles") instanceof List ? 
                (List<String>) upstreamClaims.get("roles") : List.of();
            
            Map<String, Object> policyContext = Map.of(
                "scopes", context.getAuthorizedScopes(),
                "clientId", context.getRegisteredClient().getClientId(),
                "tokenType", context.getTokenType().getValue()
            );
            
            PolicyDecision postAuthDecision = policyService.evaluatePostAuth(username, roles, policyContext);
            
            if (!postAuthDecision.isAllowed()) {
                System.err.println("❌ POST-AUTH POLICY DENIED - User: " + username + 
                    ", Reason: " + postAuthDecision.getReason());
                throw new OAuth2AuthenticationException(
                    new OAuth2Error("access_denied", 
                        "POST-AUTH POLICY DENIED: " + postAuthDecision.getReason(), null)
                );
            }
            
            System.out.println("✅ POST-AUTH POLICY PASSED - User: " + username + 
                ", Metadata: " + postAuthDecision.getMetadata());
            
            // Add policy metadata to token as custom claims
            postAuthDecision.getMetadata().forEach((key, value) -> {
                if (!RESERVED_CLAIMS.contains(key) && isSerializable(value)) {
                    context.getClaims().claim("policy_" + key, value);
                }
            });
            
            copyAllClaims(context, upstreamClaims);
        } else {
            // For plain OAuth2 users, use attributes
            Map<String, Object> upstreamClaims = oauth2User.getAttributes();
            copyAllClaims(context, upstreamClaims);
        }
    }
    
    /**
     * Copy all claims from upstream IDP to SAS token, excluding reserved claims.
     * This is completely dynamic and will work with any IDP without code changes.
     */
    private void copyAllClaims(JwtEncodingContext context, Map<String, Object> upstreamClaims) {
        upstreamClaims.entrySet().stream()
            .filter(entry -> !RESERVED_CLAIMS.contains(entry.getKey()))
            .filter(entry -> isSerializable(entry.getValue()))
            .forEach(entry -> context.getClaims().claim(entry.getKey(), entry.getValue()));
    }
    
    /**
     * Check if a value can be safely serialized in a JWT.
     * Filters out Instant objects and other non-serializable types.
     */
    private boolean isSerializable(Object value) {
        if (value == null) {
            return true;
        }
        
        // Filter out java.time.Instant which causes reflection issues
        String className = value.getClass().getName();
        if (className.equals("java.time.Instant") || 
            className.equals("java.time.LocalDateTime") ||
            className.equals("java.time.ZonedDateTime")) {
            return false;
        }
        
        // Allow standard JSON-serializable types
        return value instanceof String ||
               value instanceof Number ||
               value instanceof Boolean ||
               value instanceof Map ||
               value instanceof java.util.Collection;
    }
}
