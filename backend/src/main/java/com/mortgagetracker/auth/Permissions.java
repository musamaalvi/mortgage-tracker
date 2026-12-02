package com.mortgagetracker.auth;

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
}
