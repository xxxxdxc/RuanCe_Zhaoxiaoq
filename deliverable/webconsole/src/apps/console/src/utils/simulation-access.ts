import type { AllowedPermissionsInfo } from '#/api/generated/schema';

export const SIMULATION_ENGINEER = 'SIMULATION_ENGINEER';

/** Match the server's generic SIMULATION:WRITE check, including ALL wildcards. */
export function hasSimulationPermission(
  authority: string,
  info: AllowedPermissionsInfo,
): boolean {
  if (!['TENANT_ADMIN', 'CUSTOMER_USER'].includes(authority)) return false;
  const permissions = info.userPermissions?.genericPermissions;
  return ['SIMULATION', 'ALL'].some((resource) =>
    permissions?.[resource]?.some(
      (operation) => operation === 'WRITE' || operation === 'ALL',
    ),
  );
}

export function canAccessSimulationPath(
  path: string,
  roles: string[],
): boolean {
  if (path === '/simulation')
    return (
      roles.includes(SIMULATION_ENGINEER) || roles.includes('TENANT_ADMIN')
    );
  if (path === '/simulation/permissions') return roles.includes('TENANT_ADMIN');
  if (
    [
      '/simulation/workspace',
      '/simulation/run',
      '/dev/entrance',
      '/dev/simulation',
    ].includes(path)
  ) {
    return roles.includes(SIMULATION_ENGINEER);
  }
  return true;
}
