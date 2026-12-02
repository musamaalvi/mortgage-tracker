import { createContext, ReactNode, useContext } from 'react';

// Permission names match backend auth/Permissions.java.
export const ENTRIES_WRITE = 'entries:write';
export const ENTRIES_IMPORT = 'entries:import';
export const MORTGAGE_WRITE = 'mortgage:write';

const PermissionsContext = createContext<string[]>([]);

export function PermissionsProvider({ permissions, children }: { permissions: string[]; children: ReactNode }) {
  return <PermissionsContext.Provider value={permissions}>{children}</PermissionsContext.Provider>;
}

/**
 * Whether the logged-in user has a permission. Only used to hide controls they can't use;
 * the backend enforces every permission regardless.
 */
export function useCan(): (permission: string) => boolean {
  const permissions = useContext(PermissionsContext);
  return (permission) => permissions.includes(permission);
}
