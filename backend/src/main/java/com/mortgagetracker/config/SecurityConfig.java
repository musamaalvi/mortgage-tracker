package com.mortgagetracker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mortgagetracker.auth.AppUsers;
import com.mortgagetracker.auth.Permissions;
import com.mortgagetracker.auth.RoleAuthoritiesConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

@Configuration
@EnableConfigurationProperties(AppUsers.class)
// Turns on @PreAuthorize: each annotated method checks the caller's authorities before it runs.
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http
                // Requests authenticate with an Authorization header, which browsers never attach on their own,
                // so cross-site request forgery isn't possible and CSRF tokens aren't needed.
                .csrf(AbstractHttpConfigurer::disable)
                // No HttpSession: every request is authenticated from its own bearer token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/error").permitAll()
                        // A URL rule: checked by AuthorizationFilter before the request reaches any controller.
                        // Most permission checks are @PreAuthorize on the service methods instead.
                        .requestMatchers(HttpMethod.POST, "/api/entries/import").hasAuthority(Permissions.ENTRIES_IMPORT)
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.accessDeniedHandler(new ProblemDetailAccessDeniedHandler(objectMapper)))
                .oauth2ResourceServer(rs -> rs.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** Builds the Authentication for a valid token: the name comes from {@code sub}, authorities from roles. */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RoleAuthoritiesConverter());
        return converter;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(AppUsers appUsers, PasswordEncoder encoder) {
        if (appUsers.users() == null || appUsers.users().isEmpty()) {
            throw new IllegalStateException("At least one user must be configured under app.users");
        }
        List<UserDetails> users = appUsers.users().stream().map(u -> {
            if (u.username() == null || u.username().isBlank() || u.password() == null || u.password().isBlank()
                    || u.role() == null) {
                throw new IllegalStateException("Every user in app.users needs a username, password (set in .env) and role");
            }
            return User.withUsername(u.username())
                    .password(encoder.encode(u.password()))
                    .roles(u.role().name())
                    .build();
        }).toList();
        return new InMemoryUserDetailsManager(users);
    }

    /** Used only by the login endpoint to check a username and password before a token is issued. */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }
}
