package com.tiskish.GMporium.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * HTTP Basic auth with DM vs player roles. The logins themselves live in
 * the app_users database table now, not in this file: JpaUserDetailsService
 * reads a login's row when someone signs in, and this file only keeps the
 * password encoder (BCrypt) and the HTTP/CORS rules. Spring Boot wires
 * those two beans together into the login check automatically.
 * A production version would use a login form + sessions (or tokens)
 * instead of HTTP Basic, but the users table is already real.
 */
@Configuration
@EnableMethodSecurity // turns on @PreAuthorize
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // The React dev server runs on another origin; CSRF tokens would
                // block it. Disabled for local dev only — re-enable before deploying.
                .csrf(csrf -> csrf.disable())
                // Capacitor apps are cross-origin by nature (the phone app calls
                // the backend over the LAN), so CORS must be explicitly allowed
                // for the app's origins — see corsConfigurationSource below.
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    /*
     * THERE IS NO users() BEAN HERE ANYMORE, ON PURPOSE
     * -------------------------------------------------
     * The logins used to be hardcoded in this file (an
     * InMemoryUserDetailsManager with the DM and the four players). Now
     * they live in the app_users table, and JpaUserDetailsService reads
     * them from there. The first five rows are created by SeedData on a
     * fresh database. To change a password, change the row in the
     * database (see SETUP.md), not this file.
     */

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * CORS for the Capacitor app. The phone app runs from https://localhost
     * (Android) or capacitor://localhost (iOS), so the browser/WebView
     * treats backend calls as cross-origin and blocks them unless the
     * backend explicitly allows the origin. Credentials are on (HTTP
     * Basic), so origins must be listed explicitly, not "*". Web dev is
     * unaffected: the Vite proxy keeps it same-origin.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "http://192.168.*:*",
                "http://10.*:*",
                "https://localhost",
                "capacitor://localhost"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
