/**
 * Global system parameters (GET /api/system/params).
 *
 * The generated declaration covers everything the server describes; the two fields it
 * can only describe as `JsonNode` keep their local shape, so a rename anywhere else
 * still breaks the build.
 */
import type { SystemParams as GeneratedSystemParams } from '#/api/generated/schema';

import { apiCall } from '#/api/generated/client';

export interface UserSettings {
  includeBundleWidgetsInExport?: boolean;
  includeResourcesInExportDashboard?: boolean;
  includeResourcesInExportWidgetTypes?: boolean;
  notDisplayConfigurationAfterAddMobileBundle?: boolean;
  notDisplayConnectivityAfterAddDevice?: boolean;
  notDisplayInstructionsAfterAddEdge?: boolean;
  openedMenuSections?: string[];
}

export type SystemParams = Omit<
  GeneratedSystemParams,
  'nullsOrderStrategy' | 'userSettings'
> & {
  nullsOrderStrategy: 'default' | 'nulls_first' | 'nulls_last';
  userSettings: UserSettings;
};

/** Loaded during authentication; the rest of the app reads it from the store. */
export function getSystemParams() {
  return apiCall('get', '/api/system/params') as Promise<SystemParams>;
}
