package com.mortgagetracker.auth;

import java.util.Set;

import static com.mortgagetracker.auth.Permissions.*;

/**
 * What each role may do. Tokens carry only the role; permissions are looked up here, so changing what a
 * role can do never requires reissuing tokens or touching the code that checks permissions.
 */
public enum Role {
    OWNER(ENTRIES_READ, ENTRIES_WRITE, ENTRIES_IMPORT, NOTES_READ, MORTGAGE_WRITE),
    EDITOR(ENTRIES_READ, ENTRIES_WRITE, NOTES_READ),
    VIEWER(ENTRIES_READ);

    private final Set<String> permissions;

    Role(String... permissions) {
        this.permissions = Set.of(permissions);
    }

    public Set<String> permissions() {
        return permissions;
    }
}
