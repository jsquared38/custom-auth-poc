package com.capgemini.poc.server.authorization.controller;

import java.security.Principal;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CallbackController {

    @Autowired
    private RegisteredClientRepository registeredClientRepository;

    @GetMapping("/callback")
    public Map<String, Object> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            Principal principal) {
        
        if (error != null) {
            return Map.of(
                "status", "error",
                "error", error,
                "message", "OAuth2 authorization failed"
            );
        }

        Map<String, Object> response = Map.of(
            "status", "success",
            "message", "Authorization successful",
            "authorization_code", code != null ? code : "not provided",
            "state", state != null ? state : "not provided",
            "principal", principal != null ? principal.getName() : "not authenticated"
        );

        return response;
    }

    @GetMapping("/user")
    public Map<String, Object> user(Principal principal) {
        if (principal == null) {
            return Map.of("error", "Not authenticated");
        }

        if (principal instanceof OAuth2AuthenticationToken oauth2Token) {
            return Map.of(
                "name", oauth2Token.getName(),
                "authorities", oauth2Token.getAuthorities(),
                "attributes", oauth2Token.getPrincipal().getAttributes(),
                "client_registration_id", oauth2Token.getAuthorizedClientRegistrationId()
            );
        }

        return Map.of(
            "name", principal.getName(),
            "type", principal.getClass().getSimpleName()
        );
    }

    @GetMapping("/logout")
    public void initiateLogout(
            @RequestParam(required = false) String post_logout_redirect_uri,
            jakarta.servlet.http.HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        
        System.out.println("=== Logout Initiation (GET /logout) ===");
        System.out.println("post_logout_redirect_uri parameter: " + post_logout_redirect_uri);
        
        // Store the post_logout_redirect_uri in session before triggering actual logout
        if (post_logout_redirect_uri != null && !post_logout_redirect_uri.isEmpty()) {
            request.getSession().setAttribute("post_logout_redirect_uri", post_logout_redirect_uri);
            System.out.println("Stored post_logout_redirect_uri in session");
        }
        
        // Create a form that will POST to /logout to trigger Spring Security's logout
        String html = """
            <!DOCTYPE html>
            <html>
            <head><title>Logging out...</title></head>
            <body>
            <form id="logoutForm" method="post" action="/logout">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            </form>
            <script>document.getElementById('logoutForm').submit();</script>
            <p>Logging out...</p>
            </body>
            </html>
            """;
        
        response.setContentType("text/html");
        response.getWriter().write(html);
    }
    
    @GetMapping("/logout/callback")
    public void logoutCallback(
            jakarta.servlet.http.HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        
        System.out.println("=== Logout Callback Handler ===");
        
        // Get the stored post_logout_redirect_uri from cookie
        String clientRedirectUri = null;
        if (request.getCookies() != null) {
            System.out.println("Checking cookies...");
            for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
                if ("post_logout_redirect_uri".equals(cookie.getName())) {
                    clientRedirectUri = java.net.URLDecoder.decode(cookie.getValue(), java.nio.charset.StandardCharsets.UTF_8);
                    System.out.println("Found post_logout_redirect_uri cookie: " + clientRedirectUri);
                    // Clear the cookie
                    jakarta.servlet.http.Cookie clearCookie = new jakarta.servlet.http.Cookie("post_logout_redirect_uri", "");
                    clearCookie.setPath("/");
                    clearCookie.setMaxAge(0);
                    response.addCookie(clearCookie);
                    break;
                }
            }
        }
        
        if (clientRedirectUri == null) {
            System.out.println("No post_logout_redirect_uri cookie found");
        }
        
        // Validate the redirect URI against registered clients
        if (clientRedirectUri != null && isValidRedirectUri(clientRedirectUri)) {
            System.out.println("Redirecting to validated client URI: " + clientRedirectUri);
            response.sendRedirect(clientRedirectUri);
        } else {
            // Invalid or missing redirect URI, go to Authorization Server home
            System.out.println("No valid client redirect URI, redirecting to Authorization Server root");
            response.sendRedirect("/");
        }
    }
    
    private boolean isValidRedirectUri(String uri) {
        // Get the oauth2-client and check if the URI matches its redirect URIs
        try {
            var client = registeredClientRepository.findByClientId("oauth2-client");
            if (client != null) {
                // Check if the URI matches any registered redirect URI (exact match or wildcard)
                for (String registeredUri : client.getRedirectUris()) {
                    // Exact match
                    if (uri.equals(registeredUri)) {
                        System.out.println("✓ Valid redirect URI (exact match): " + uri);
                        return true;
                    }
                    // Wildcard match: http://localhost:9090/* matches http://localhost:9090/anything
                    if (registeredUri.endsWith("/*")) {
                        String prefix = registeredUri.substring(0, registeredUri.length() - 1); // Keep the trailing /
                        if (uri.startsWith(prefix)) {
                            System.out.println("✓ Valid redirect URI (wildcard match): " + uri + " matches " + registeredUri);
                            return true;
                        }
                    }
                }
                System.err.println("✗ Invalid redirect URI: " + uri + " does not match any registered URIs: " + client.getRedirectUris());
            }
        } catch (Exception e) {
            // Log error and return false
            System.err.println("Error validating redirect URI: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    @GetMapping("/")
    public String home() {
        return """
            <h1>Spring Authorization Server Demo</h1>
            <p>Available endpoints:</p>
            <ul>
                <li><a href="/callback">/callback</a> - OAuth2 callback endpoint</li>
                <li><a href="/user">/user</a> - User information</li>
                <li><a href="/oauth2/authorize?response_type=code&client_id=my-client&redirect_uri=http://localhost:8080/callback&scope=openid profile">Test OAuth2 Flow</a></li>
            </ul>
            """;
    }
}