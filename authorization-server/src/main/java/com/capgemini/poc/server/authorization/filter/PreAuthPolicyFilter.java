package com.capgemini.poc.server.authorization.filter;

import com.capgemini.poc.server.authorization.policy.PolicyDecision;
import com.capgemini.poc.server.authorization.policy.PolicyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * Pre-authentication policy filter.
 * Evaluates OPA policies before allowing authentication to proceed.
 * This runs early in the authentication flow to make policy decisions
 * before credentials are validated or tokens are issued.
 */
@Component
public class PreAuthPolicyFilter extends OncePerRequestFilter {
    
    private static final Logger log = LoggerFactory.getLogger(PreAuthPolicyFilter.class);
    
    private final PolicyService policyService;
    
    public PreAuthPolicyFilter(PolicyService policyService) {
        this.policyService = policyService;
    }
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, 
                                     FilterChain filterChain) throws ServletException, IOException {
        
        // Only evaluate pre-auth policy for OAuth2 authorization endpoint (initial request)
        String requestUri = request.getRequestURI();
        if (!requestUri.contains("/oauth2/authorize")) {
            filterChain.doFilter(request, response);
            return;
        }
        
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        // Check policy BEFORE authentication (when user first arrives)
        // At this point, user is either anonymous or returning from upstream IDP
        String username = "anonymous";
        
        // If already authenticated (returning from Keycloak), get username
        if (authentication != null && authentication.isAuthenticated() && 
            authentication instanceof OAuth2AuthenticationToken oauth2Token) {
            OAuth2User oauth2User = oauth2Token.getPrincipal();
            username = extractUsername(oauth2User);
        }
        
        // Build policy context with request information
        Map<String, Object> policyContext = Map.of(
            "ipAddress", getClientIpAddress(request),
            "userAgent", request.getHeader("User-Agent") != null ? request.getHeader("User-Agent") : "unknown",
            "requestUri", requestUri,
            "method", request.getMethod(),
            "timestamp", System.currentTimeMillis(),
            "authenticated", authentication != null && authentication.isAuthenticated()
        );
        
        log.info("🔍 Evaluating pre-auth policy for user: {} from IP: {}", 
            username, policyContext.get("ipAddress"));
        
        // Evaluate pre-authentication policy
        PolicyDecision decision = policyService.evaluatePreAuth(username, policyContext);
        
        if (!decision.isAllowed()) {
            log.warn("⛔ Pre-auth policy DENIED for user: {} - Reason: {}", 
                username, decision.getReason());
            
            // Return error to OAuth2 client
            String redirectUri = request.getParameter("redirect_uri");
            String state = request.getParameter("state");
            
            if (redirectUri != null && state != null) {
                // Extract base URL from redirect_uri to construct error page URL
                String baseUrl = redirectUri.substring(0, redirectUri.indexOf("/login/oauth2/code"));
                String errorRedirect = baseUrl + "/error/pre" +
                    "?error=access_denied" +
                    "&error_description=PRE-AUTH+POLICY+DENIED:+" + 
                    decision.getReason().replace(" ", "+");
                response.sendRedirect(errorRedirect);
            } else {
                // Fallback JSON response
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write(String.format(
                    "{\"error\": \"access_denied\", \"error_description\": \"PRE-AUTH POLICY DENIED: %s\"}", 
                    decision.getReason()
                ));
            }
            return;
        }
        
        log.info("✅ Pre-auth policy ALLOWED for user: {}", username);
        
        filterChain.doFilter(request, response);
    }
    
    private String extractUsername(OAuth2User oauth2User) {
        // Try common username claims
        Object username = oauth2User.getAttribute("preferred_username");
        if (username != null) return username.toString();
        
        username = oauth2User.getAttribute("email");
        if (username != null) return username.toString();
        
        username = oauth2User.getAttribute("sub");
        if (username != null) return username.toString();
        
        return oauth2User.getName();
    }
    
    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
