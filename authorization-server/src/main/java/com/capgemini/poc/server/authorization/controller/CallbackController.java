package com.capgemini.poc.server.authorization.controller;

import java.security.Principal;
import java.util.Map;

import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CallbackController {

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