package com.mortgagetracker.auth;

import org.springframework.security.core.Authentication;

/**
 * The actions code checks for. These are compile-time constants so they can be used inside
 * {@code @PreAuthorize} expressions, e.g. {@code @PreAuthorize("hasAuthority('" + Permissions.ENTRIES_WRITE + "')")}.
 */
public final class Permissions {

    private Permissions() {}

    public static final String ENTRIES_READ = "entries:read";
    public static final String ENTRIES_WRITE = "entries:write";
    public static final String ENTRIES_IMPORT = "entries:import";
    public static final String NOTES_READ = "notes:read";
    public static final String MORTGAGE_WRITE = "mortgage:write";

    /** For checks inside business logic, where the outcome changes the data rather than allowing the call. */
    public static boolean has(Authentication auth, String permission) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(permission));
    }
}
