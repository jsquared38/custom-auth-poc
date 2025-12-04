package com.capgemini.poc.server.authorization.controller;

import com.capgemini.poc.server.authorization.policy.MockPolicyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller for managing mock OPA policy flags.
 * Provides unsecured endpoints to toggle policy decisions for testing.
 * 
 * This is intentionally unsecured for POC/demo purposes.
 * In production, these endpoints should be secured or removed.
 */
@RestController
@RequestMapping("/policy")
public class PolicyController {
    
    private static final Logger log = LoggerFactory.getLogger(PolicyController.class);
    
    private final MockPolicyService policyService;
    
    public PolicyController(MockPolicyService policyService) {
        this.policyService = policyService;
    }
    
    /**
     * Get current policy flag states
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(Map.of(
            "preAuth", policyService.isPreAuthAllowed() ? "ALLOW" : "DENY",
            "postAuth", policyService.isPostAuthAllowed() ? "ALLOW" : "DENY"
        ));
    }
    
    /**
     * Set pre-auth policy to ALLOW
     */
    @PostMapping("/pre-auth/allow")
    public ResponseEntity<Map<String, String>> allowPreAuth() {
        log.info("📡 HTTP Request: Setting pre-auth policy to ALLOW");
        policyService.setPreAuthAllowed(true);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "policy", "pre-auth",
            "action", "ALLOW"
        ));
    }
    
    /**
     * Set pre-auth policy to DENY
     */
    @PostMapping("/pre-auth/deny")
    public ResponseEntity<Map<String, String>> denyPreAuth() {
        log.info("📡 HTTP Request: Setting pre-auth policy to DENY");
        policyService.setPreAuthAllowed(false);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "policy", "pre-auth",
            "action", "DENY"
        ));
    }
    
    /**
     * Set post-auth policy to ALLOW
     */
    @PostMapping("/post-auth/allow")
    public ResponseEntity<Map<String, String>> allowPostAuth() {
        log.info("📡 HTTP Request: Setting post-auth policy to ALLOW");
        policyService.setPostAuthAllowed(true);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "policy", "post-auth",
            "action", "ALLOW"
        ));
    }
    
    /**
     * Set post-auth policy to DENY
     */
    @PostMapping("/post-auth/deny")
    public ResponseEntity<Map<String, String>> denyPostAuth() {
        log.info("📡 HTTP Request: Setting post-auth policy to DENY");
        policyService.setPostAuthAllowed(false);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "policy", "post-auth",
            "action", "DENY"
        ));
    }
    
    /**
     * Reset all policies to ALLOW (default state)
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        log.info("📡 HTTP Request: Resetting all policies to ALLOW");
        policyService.setPreAuthAllowed(true);
        policyService.setPostAuthAllowed(true);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "message", "All policies reset to ALLOW"
        ));
    }
}
