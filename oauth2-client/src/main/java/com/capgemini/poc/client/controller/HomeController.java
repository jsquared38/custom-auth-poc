package com.capgemini.poc.client.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.client.RestTemplate;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class HomeController {
    
    private static final Logger log = LoggerFactory.getLogger(HomeController.class);
    private final RestTemplate restTemplate = new RestTemplate();
    
    @Value("${spring.security.oauth2.client.provider.my-auth-server.issuer-uri:http://localhost:8080}")
    private String authServerUrl;

    @GetMapping("/")
    public String index(Model model) {
        // Get policy status from Authorization Server
        try {
            String policyStatusUrl = authServerUrl + "/policy/status";
            @SuppressWarnings("unchecked")
            Map<String, String> policyStatus = restTemplate.getForObject(policyStatusUrl, Map.class);
            model.addAttribute("policyStatus", policyStatus);
        } catch (Exception e) {
            log.warn("Could not fetch policy status: {}", e.getMessage());
            model.addAttribute("policyStatus", Map.of("error", "Could not connect to policy service"));
        }
        return "index";
    }
    
    @GetMapping("/error/pre")
    public String preAuthError(HttpServletRequest request, Model model) {
        String errorDescription = request.getParameter("error_description");
        model.addAttribute("errorType", "PRE-AUTHENTICATION POLICY DENIED");
        model.addAttribute("errorDescription", errorDescription != null ? errorDescription : "Pre-authentication policy check failed");
        
        // Get policy status
        try {
            String policyStatusUrl = authServerUrl + "/policy/status";
            @SuppressWarnings("unchecked")
            Map<String, String> policyStatus = restTemplate.getForObject(policyStatusUrl, Map.class);
            model.addAttribute("policyStatus", policyStatus);
        } catch (Exception e) {
            log.warn("Could not fetch policy status: {}", e.getMessage());
        }
        
        return "index";
    }
    
    @GetMapping("/error/post")
    public String postAuthError(HttpServletRequest request, Model model) {
        String errorDescription = request.getParameter("error_description");
        model.addAttribute("errorType", "POST-AUTHENTICATION POLICY DENIED");
        model.addAttribute("errorDescription", errorDescription != null ? errorDescription : "Post-authentication policy check failed");
        
        // Get policy status
        try {
            String policyStatusUrl = authServerUrl + "/policy/status";
            @SuppressWarnings("unchecked")
            Map<String, String> policyStatus = restTemplate.getForObject(policyStatusUrl, Map.class);
            model.addAttribute("policyStatus", policyStatus);
        } catch (Exception e) {
            log.warn("Could not fetch policy status: {}", e.getMessage());
        }
        
        return "index";
    }

    @GetMapping("/home")
    public String home(
            Model model,
            @AuthenticationPrincipal OAuth2User principal,
            @RegisteredOAuth2AuthorizedClient(registrationId = "my-auth-server") OAuth2AuthorizedClient authorizedClient) {
        
        try {
            if (principal != null && authorizedClient == null) {
                log.warn("Authorized client is null, user may need to re-authenticate");
            }
            if (principal != null) {
                // Basic user info
                model.addAttribute("userName", principal.getAttribute("name"));
                model.addAttribute("userEmail", principal.getAttribute("email"));
                model.addAttribute("userAttributes", principal.getAttributes());
                
                // Add ID token if available (for OIDC)
                if (principal instanceof OidcUser) {
                    OidcUser oidcUser = (OidcUser) principal;
                    String idToken = oidcUser.getIdToken().getTokenValue();
                    Map<String, Object> idTokenClaims = oidcUser.getIdToken().getClaims();
                    
                    model.addAttribute("idToken", idToken);
                    model.addAttribute("idTokenClaims", sortedClaims(idTokenClaims));
                    model.addAttribute("decodedIdToken", decodeJwt(idToken));
                    
                    // Token metadata
                    if (oidcUser.getIdToken().getIssuedAt() != null) {
                        model.addAttribute("idTokenIssuedAt", oidcUser.getIdToken().getIssuedAt());
                    }
                    if (oidcUser.getIdToken().getExpiresAt() != null) {
                        model.addAttribute("idTokenExpiresAt", oidcUser.getIdToken().getExpiresAt());
                        model.addAttribute("idTokenExpired", oidcUser.getIdToken().getExpiresAt().isBefore(Instant.now()));
                    }
                }
                
                // Add access token
                if (authorizedClient != null) {
                    String accessToken = authorizedClient.getAccessToken().getTokenValue();
                    model.addAttribute("accessToken", accessToken);
                    model.addAttribute("clientName", authorizedClient.getClientRegistration().getClientName());
                    model.addAttribute("decodedAccessToken", decodeJwt(accessToken));
                    
                    // Access token metadata
                    if (authorizedClient.getAccessToken().getIssuedAt() != null) {
                        model.addAttribute("accessTokenIssuedAt", authorizedClient.getAccessToken().getIssuedAt());
                    }
                    if (authorizedClient.getAccessToken().getExpiresAt() != null) {
                        model.addAttribute("accessTokenExpiresAt", authorizedClient.getAccessToken().getExpiresAt());
                        model.addAttribute("accessTokenExpired", authorizedClient.getAccessToken().getExpiresAt().isBefore(Instant.now()));
                    }
                    
                    // Scopes
                    if (authorizedClient.getAccessToken().getScopes() != null) {
                        model.addAttribute("scopes", authorizedClient.getAccessToken().getScopes());
                    }
                } else {
                    log.warn("Authorized client is null - access token will not be available");
                }
                
                // Get policy status from Authorization Server
                try {
                    String policyStatusUrl = authServerUrl + "/policy/status";
                    @SuppressWarnings("unchecked")
                    Map<String, String> policyStatus = restTemplate.getForObject(policyStatusUrl, Map.class);
                    model.addAttribute("policyStatus", policyStatus);
                } catch (Exception e) {
                    log.warn("Could not fetch policy status: {}", e.getMessage());
                    model.addAttribute("policyStatus", Map.of("error", "Could not connect to policy service"));
                }
            }
        } catch (Exception e) {
            log.error("Error processing home page", e);
            model.addAttribute("error", "Error loading user information: " + e.getMessage());
        }
        
        return "home";
    }
    
    @PostMapping("/policy/pre-auth/allow")
    public ResponseEntity<String> allowPreAuth() {
        try {
            String url = authServerUrl + "/policy/pre-auth/allow";
            restTemplate.postForEntity(url, null, String.class);
            return ResponseEntity.ok("Pre-auth policy set to ALLOW");
        } catch (Exception e) {
            log.error("Error setting pre-auth policy", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error: " + e.getMessage());
        }
    }
    
    @PostMapping("/policy/pre-auth/deny")
    public ResponseEntity<String> denyPreAuth() {
        try {
            String url = authServerUrl + "/policy/pre-auth/deny";
            restTemplate.postForEntity(url, null, String.class);
            return ResponseEntity.ok("Pre-auth policy set to DENY");
        } catch (Exception e) {
            log.error("Error setting pre-auth policy", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error: " + e.getMessage());
        }
    }
    
    @PostMapping("/policy/post-auth/allow")
    public ResponseEntity<String> allowPostAuth() {
        try {
            String url = authServerUrl + "/policy/post-auth/allow";
            restTemplate.postForEntity(url, null, String.class);
            return ResponseEntity.ok("Post-auth policy set to ALLOW");
        } catch (Exception e) {
            log.error("Error setting post-auth policy", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error: " + e.getMessage());
        }
    }
    
    @PostMapping("/policy/post-auth/deny")
    public ResponseEntity<String> denyPostAuth() {
        try {
            String url = authServerUrl + "/policy/post-auth/deny";
            restTemplate.postForEntity(url, null, String.class);
            return ResponseEntity.ok("Post-auth policy set to DENY");
        } catch (Exception e) {
            log.error("Error setting post-auth policy", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error: " + e.getMessage());
        }
    }
    
    @PostMapping("/policy/reset")
    public ResponseEntity<String> resetPolicies() {
        try {
            String url = authServerUrl + "/policy/reset";
            restTemplate.postForEntity(url, null, String.class);
            return ResponseEntity.ok("All policies reset to ALLOW");
        } catch (Exception e) {
            log.error("Error resetting policies", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Error: " + e.getMessage());
        }
    }
    
    /**
     * Decode JWT token into header, payload, and signature components
     */
    private Map<String, Object> decodeJwt(String token) {
        Map<String, Object> decoded = new LinkedHashMap<>();
        
        try {
            String[] parts = token.split("\\.");
            
            if (parts.length >= 2) {
                // Decode header
                String header = new String(Base64.getUrlDecoder().decode(parts[0]));
                decoded.put("header", parseJson(header));
                
                // Decode payload
                String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
                decoded.put("payload", parseJson(payload));
                
                // Add signature (keep encoded)
                if (parts.length == 3) {
                    decoded.put("signature", parts[2]);
                }
            }
        } catch (Exception e) {
            log.error("Error decoding JWT: {}", e.getMessage());
            decoded.put("error", "Failed to decode JWT: " + e.getMessage());
        }
        
        return decoded;
    }
    
    /**
     * Parse JSON string to Map
     */
    private Map<String, Object> parseJson(String json) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.error("Error parsing JSON: {}", e.getMessage());
            return Map.of("error", "Failed to parse JSON");
        }
    }
    
    /**
     * Sort claims alphabetically for better display
     */
    private Map<String, Object> sortedClaims(Map<String, Object> claims) {
        return claims.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                Map.Entry::getValue,
                (e1, e2) -> e1,
                LinkedHashMap::new
            ));
    }

    @PostMapping("/perform-logout")
    public String performLogout(HttpServletRequest request) {
        // Trigger Spring Security logout which will:
        // 1. Invalidate local session
        // 2. Trigger OIDC RP-Initiated Logout to Authorization Server
        // 3. Authorization Server will logout from Keycloak
        return "redirect:/logout";
    }
}
