package com.capgemini.poc.server.authorization.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration

public class KeycloakClientConfig {

    @Value("${server.port:8080}")
    private int serverPort;

    @Bean
    @Order(2)
    SecurityFilterChain keycloakClientSecurityFilterChain(HttpSecurity http) throws Exception {
        // Use localhost:8081 for browser redirects (external access)
        String keycloakLogoutUrl = "http://localhost:8081/realms/test_realm/protocol/openid-connect/logout";
        String postLogoutRedirectUri = "http://localhost:" + serverPort + "/";
        
        http.authorizeHttpRequests(auth -> auth
                    .requestMatchers("/logout/callback").permitAll()
                    .anyRequest().authenticated())
                .oauth2Login(Customizer.withDefaults())
                .logout(logout -> logout
                    .logoutSuccessHandler(new OidcClientLogoutHandler(keycloakLogoutUrl, postLogoutRedirectUri))
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID", "AUTH_SERVER_SESSION")
                );
        return http.build();
    }

}
