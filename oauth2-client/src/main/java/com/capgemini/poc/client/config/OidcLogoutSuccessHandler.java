package com.capgemini.poc.client.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Custom logout handler that implements OIDC RP-Initiated Logout
 * Redirects to the Authorization Server's end_session_endpoint to logout from upstream IDPs
 */
public class OidcLogoutSuccessHandler implements LogoutSuccessHandler {

    private final String postLogoutRedirectUri;

    public OidcLogoutSuccessHandler(String postLogoutRedirectUri) {
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    @Override
    public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
                                Authentication authentication) throws IOException, ServletException {
        
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser) {
            OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
            
            // Get the issuer URL from the ID token (Authorization Server URL)
            String issuer = oidcUser.getIssuer().toString();
            
            // Build logout URL with post_logout_redirect_uri parameter
            String logoutUrl = UriComponentsBuilder.fromUriString(issuer + "/logout")
                    .queryParam("post_logout_redirect_uri", postLogoutRedirectUri)
                    .build()
                    .toUriString();
            
            System.out.println("OAuth2 Client: Redirecting to Authorization Server logout: " + logoutUrl);
            
            response.sendRedirect(logoutUrl);
        } else {
            // No OIDC user, just redirect to home
            response.sendRedirect(postLogoutRedirectUri);
        }
    }
}
