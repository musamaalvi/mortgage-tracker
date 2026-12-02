package com.mortgagetracker.auth;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Turns a token's {@code roles} claim into authorities: {@code ROLE_<role>} plus every permission the role
 * grants (see {@link Role}). Unknown roles are ignored, so a token can never grant more than {@link Role} allows.
 */
public class RoleAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<String> roleNames = jwt.getClaimAsStringList(TokenService.ROLES_CLAIM);
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roleNames == null) {
            return authorities;
        }
        for (String name : roleNames) {
            Role role;
            try {
                role = Role.valueOf(name);
            } catch (IllegalArgumentException e) {
                continue;
            }
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
            role.permissions().forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
        }
        return authorities;
    }
}
