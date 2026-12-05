package com.mortgagetracker.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    /** Field names follow OAuth2's access_token / token_type / expires_in. */
    public record LoginResponse(String username, String accessToken, String tokenType, long expiresIn) {}

    public record MeResponse(String username, List<String> roles, List<String> permissions) {}

    private static final String ROLE_PREFIX = "ROLE_";

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;

    public AuthController(AuthenticationManager authenticationManager, TokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    /**
     * Checks the username and password once and hands back a token. Nothing is remembered on the server:
     * the client sends the token with every later request. Logging out is the client discarding it.
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body) {
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(body.username(), body.password()));
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        TokenService.IssuedToken token = tokenService.issue(auth);
        return new LoginResponse(auth.getName(), token.value(), "Bearer", token.expiresInSeconds());
    }

    /** {@code auth} was built from the request's bearer token (name from {@code sub}, authorities from roles). */
    @GetMapping("/me")
    public MeResponse me(Authentication auth) {
        List<String> authorities = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
        List<String> roles = authorities.stream()
                .filter(a -> a.startsWith(ROLE_PREFIX))
                .map(a -> a.substring(ROLE_PREFIX.length()))
                .toList();
        List<String> permissions = authorities.stream().filter(a -> !a.startsWith(ROLE_PREFIX)).toList();
        return new MeResponse(auth.getName(), roles, permissions);
    }
}
