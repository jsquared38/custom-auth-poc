package com.capgemini.poc.server.authorization.policy;

import java.util.Map;

/**
 * Service interface for OPA policy evaluation.
 * This abstraction allows for easy swapping between mock and real OPA implementations.
 */
public interface PolicyService {
    
    /**
     * Evaluate pre-authentication policy.
     * Called before user authentication to determine if login should proceed.
     * 
     * @param username The username attempting to authenticate
     * @param context Additional context (IP address, time, client info, etc.)
     * @return Policy decision indicating if authentication should proceed
     */
    PolicyDecision evaluatePreAuth(String username, Map<String, Object> context);
    
    /**
     * Evaluate post-authentication policy.
     * Called after successful authentication during token generation.
     * Can be used to add additional claims or deny token issuance.
     * 
     * @param username The authenticated username
     * @param roles User's roles
     * @param context Additional context (scopes, client info, etc.)
     * @return Policy decision indicating if token should be issued
     */
    PolicyDecision evaluatePostAuth(String username, java.util.List<String> roles, Map<String, Object> context);
    
    /**
     * Evaluate authorization policy for specific resource access.
     * 
     * @param username The authenticated username
     * @param action The action being attempted (e.g., "read", "write", "delete")
     * @param resource The resource being accessed
     * @param context Additional context
     * @return Policy decision indicating if action is allowed
     */
    PolicyDecision evaluateAuthorization(String username, String action, String resource, Map<String, Object> context);
}
