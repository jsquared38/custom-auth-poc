package com.capgemini.poc.server.authorization.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Custom logout handler for Authorization Server that propagates logout to upstream Keycloak IDP
 * and then redirects back to the OAuth2 client
 */
public class OidcClientLogoutHandler implements LogoutSuccessHandler {

    private final String keycloakLogoutUrl;
    private final String postLogoutRedirectUri;

    public OidcClientLogoutHandler(String keycloakLogoutUrl, String postLogoutRedirectUri) {
        this.keycloakLogoutUrl = keycloakLogoutUrl;
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    // todo: we need to make sure the redirect to a client can happen not try to relogin
    @Override
    public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
                                Authentication authentication) throws IOException, ServletException {
        
        System.out.println("=== OidcClientLogoutHandler.onLogoutSuccess ===");
        
        // Get the post_logout_redirect_uri from session (stored by GET /logout endpoint)
        HttpSession session = request.getSession(false);
        String clientRedirectUri = null;
        if (session != null) {
            clientRedirectUri = (String) session.getAttribute("post_logout_redirect_uri");
            System.out.println("Client redirect URI from session: " + clientRedirectUri);
        } else {
            System.out.println("No session available");
        }
        
        // If authenticated via OIDC with Keycloak, redirect to Keycloak logout first
        if (authentication instanceof OAuth2AuthenticationToken) {
            OAuth2AuthenticationToken oauth2Token = (OAuth2AuthenticationToken) authentication;
            
            if (oauth2Token.getPrincipal() instanceof OidcUser) {
                OidcUser oidcUser = (OidcUser) oauth2Token.getPrincipal();
                String idToken = oidcUser.getIdToken().getTokenValue();
                
                System.out.println("OIDC authentication detected, will propagate logout to Keycloak");
                
                // Store client redirect URI in a temporary cookie (will be validated later)
                if (clientRedirectUri != null && !clientRedirectUri.isEmpty()) {
                    String encodedUri = URLEncoder.encode(clientRedirectUri, StandardCharsets.UTF_8);
                    System.out.println("Setting post_logout_redirect_uri cookie with value: " + encodedUri);
                    
                    jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie(
                        "post_logout_redirect_uri", 
                        encodedUri
                    );
                    cookie.setPath("/");
                    cookie.setMaxAge(60); // 60 seconds should be enough
                    cookie.setHttpOnly(true);
                    response.addCookie(cookie);
                    System.out.println("Cookie set successfully");
                }
                
                // Redirect to Keycloak logout, then back to our logout callback endpoint
                String callbackUrl = postLogoutRedirectUri.replaceAll("/$", "") + "/logout/callback";
                String logoutUrl = UriComponentsBuilder.fromUriString(keycloakLogoutUrl)
                        .queryParam("id_token_hint", idToken)
                        .queryParam("post_logout_redirect_uri", callbackUrl)
                        .build()
                        .toUriString();
                
                System.out.println("Redirecting to Keycloak logout: " + logoutUrl);
                response.sendRedirect(logoutUrl);
                return;
            }
        }
        
        System.out.println("No OIDC authentication, direct redirect");
        // No OIDC authentication, redirect to client if provided, otherwise to root
        if (clientRedirectUri != null && !clientRedirectUri.isEmpty()) {
            response.sendRedirect(clientRedirectUri);
        } else {
            response.sendRedirect(postLogoutRedirectUri);
        }
    }
}
