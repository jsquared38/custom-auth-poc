package com.capgemini.poc.server.authorization.policy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Mock implementation of PolicyService for POC/testing purposes.
 * Simulates OPA policy evaluation with simple allow/deny flags that can be toggled via HTTP.
 * 
 * Use PolicyController endpoints to toggle:
 * - POST /policy/pre-auth/allow
 * - POST /policy/pre-auth/deny
 * - POST /policy/post-auth/allow
 * - POST /policy/post-auth/deny
 * 
 * To replace with real OPA:
 * 1. Add OPA client dependency (e.g., com.bisnode.opa:opa-java-client)
 * 2. Create OpaClientPolicyService implementing PolicyService
 * 3. Configure OPA endpoint in application.yml
 * 4. Update @Primary annotation or use @Profile to switch implementations
 */
@Service
public class MockPolicyService implements PolicyService {
    
    private static final Logger log = LoggerFactory.getLogger(MockPolicyService.class);
    
    // Flags to control policy decisions - can be toggled at runtime
    private final AtomicBoolean preAuthAllowed = new AtomicBoolean(true);
    private final AtomicBoolean postAuthAllowed = new AtomicBoolean(true);
    
    @Override
    public PolicyDecision evaluatePreAuth(String username, Map<String, Object> context) {
        log.info("🔒 [MOCK OPA] Pre-auth policy check for user: {}", username);
        log.debug("Pre-auth context: {}", context);
        
        boolean allowed = preAuthAllowed.get();
        
        if (!allowed) {
            log.warn("⛔ Pre-auth DENIED for user: {} (flag is set to deny)", username);
            return new PolicyDecision(false, "Pre-authentication denied by policy flag", 
                Map.of("policy", "pre_auth", "flag", "deny"));
        }
        
        log.info("✅ Pre-auth ALLOWED for user: {} (flag is set to allow)", username);
        return new PolicyDecision(true, "Pre-authentication allowed by policy flag", 
            Map.of("policy", "pre_auth", "flag", "allow"));
    }
    
    @Override
    public PolicyDecision evaluatePostAuth(String username, List<String> roles, Map<String, Object> context) {
        log.info("🔒 [MOCK OPA] Post-auth policy check for user: {} with roles: {}", username, roles);
        log.debug("Post-auth context: {}", context);
        
        boolean allowed = postAuthAllowed.get();
        
        if (!allowed) {
            log.warn("⛔ Post-auth DENIED for user: {} (flag is set to deny)", username);
            return new PolicyDecision(false, "Post-authentication denied by policy flag", 
                Map.of("policy", "post_auth", "flag", "deny", "roles", roles));
        }
        
        log.info("✅ Post-auth ALLOWED for user: {} with roles: {} (flag is set to allow)", username, roles);
        
        // Add metadata based on roles
        Map<String, Object> metadata = Map.of(
            "policy", "post_auth",
            "flag", "allow",
            "roles", roles,
            "highest_role", determineHighestRole(roles)
        );
        
        return new PolicyDecision(true, "Post-authentication allowed by policy flag", metadata);
    }
    
    @Override
    public PolicyDecision evaluateAuthorization(String username, String action, String resource, 
                                                 Map<String, Object> context) {
        log.info("🔒 [MOCK OPA] Authorization check - user: {}, action: {}, resource: {}", 
            username, action, resource);
        
        // For now, authorization always allows (can be extended later if needed)
        return new PolicyDecision(true, "Authorization allowed", 
            Map.of("policy", "authorization", "action", action, "resource", resource));
    }
    
    // Methods to toggle flags
    public void setPreAuthAllowed(boolean allowed) {
        preAuthAllowed.set(allowed);
        log.info("🔧 Pre-auth policy flag set to: {}", allowed ? "ALLOW" : "DENY");
    }
    
    public void setPostAuthAllowed(boolean allowed) {
        postAuthAllowed.set(allowed);
        log.info("🔧 Post-auth policy flag set to: {}", allowed ? "ALLOW" : "DENY");
    }
    
    public boolean isPreAuthAllowed() {
        return preAuthAllowed.get();
    }
    
    public boolean isPostAuthAllowed() {
        return postAuthAllowed.get();
    }
    
    private String determineHighestRole(List<String> roles) {
        if (roles.contains("acme-admin")) return "admin";
        if (roles.contains("acme-developer")) return "developer";
        if (roles.contains("acme-viewer")) return "viewer";
        return "none";
    }
}
