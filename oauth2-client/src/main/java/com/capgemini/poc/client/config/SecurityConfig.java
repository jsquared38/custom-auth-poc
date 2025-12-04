package com.capgemini.poc.client.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${server.port:9090}")
    private int serverPort;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        String postLogoutRedirectUri = "http://localhost:" + serverPort + "/";
        
        http
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/", "/error", "/error/**", "/webjars/**", "/css/**", "/policy/**").permitAll()
                .anyRequest().authenticated()
            )
            .csrf(csrf -> csrf.ignoringRequestMatchers("/policy/**"))
            .oauth2Login(oauth2 -> oauth2
                .defaultSuccessUrl("/home", true)
                .failureHandler(oauth2AuthenticationFailureHandler())
            )
            .logout(logout -> logout
                .logoutSuccessHandler(new OidcLogoutSuccessHandler(postLogoutRedirectUri))
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID", "OAUTH2_CLIENT_SESSION")
            );
        
        return http.build();
    }
    
    @Bean
    public AuthenticationFailureHandler oauth2AuthenticationFailureHandler() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) -> {
            String errorMessage = exception.getMessage();
            
            // Check if this is a post-auth policy denial
            if (exception instanceof OAuth2AuthenticationException && 
                errorMessage != null && errorMessage.contains("POST-AUTH POLICY DENIED")) {
                
                // Redirect to /error/post
                String encodedMessage = URLEncoder.encode(errorMessage, StandardCharsets.UTF_8);
                response.sendRedirect("/error/post?error=access_denied&error_description=" + encodedMessage);
            } else {
                // Default error handling - redirect to home page with error parameter
                String encodedMessage = errorMessage != null ? 
                    URLEncoder.encode(errorMessage, StandardCharsets.UTF_8) : 
                    "Authentication+failed";
                response.sendRedirect("/?error=access_denied&error_description=" + encodedMessage);
            }
        };
    }
}
