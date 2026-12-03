import type { DataKey, ResolvedEntity } from './types';

import { getDeviceById, getTenantDevices } from '#/api/console/device';

/**
 * Resolves dashboard entity aliases to concrete entities.
 *
 * Supported filters: `singleEntity`, `deviceType`. Everything else resolves to
 * an empty list and the widget renders an explanation instead of failing.
 */
export async function resolveAlias(
  alias: { filter?: any } | undefined,
): Promise<ResolvedEntity[]> {
  const filter = alias?.filter;
  if (!filter) return [];

  if (filter.type === 'singleEntity' && filter.singleEntity?.id) {
    return [
      {
        entityType: filter.singleEntity.entityType,
        id: filter.singleEntity.id,
        name: filter.singleEntity.id,
      },
    ];
  }

  if (filter.type === 'deviceType') {
    const types: string[] = filter.deviceTypes?.length ? filter.deviceTypes : [''];
    const result: ResolvedEntity[] = [];
    for (const type of types) {
      const page = await getTenantDevices({
        page: 0,
        pageSize: 100,
        type: type || undefined,
      } as any);
      const nameFilter = (filter.deviceNameFilter ?? '').toLowerCase().trim();
      for (const device of page.data ?? []) {
        const name = device.name ?? '';
        if (nameFilter && !name.toLowerCase().includes(nameFilter)) continue;
        result.push({
          entityType: 'DEVICE',
          id: device.id?.id ?? '',
          name,
        });
      }
    }
    return result;
  }

  if (filter.type === 'deviceList' && Array.isArray(filter.deviceIds)) {
    const result: ResolvedEntity[] = [];
    for (const deviceId of filter.deviceIds) {
      const device = await getDeviceById(deviceId).catch(() => null);
      result.push({
        entityType: 'DEVICE',
        id: deviceId,
        name: (device as any)?.name ?? deviceId,
      });
    }
    return result;
  }

  if (filter.type === 'entityList' && Array.isArray(filter.entityIds)) {
    const entityType = filter.entityType ?? 'DEVICE';
    return filter.entityIds.map((id: string) => ({
      entityType,
      id,
      name: id,
    }));
  }

  return [];
}

/** Formats a telemetry value for display, honouring `units` and `decimals`. */
export function formatValue(
  value: unknown,
  dataKey?: DataKey,
): string {
  if (value === null || value === undefined || value === '') return '—';
  if (typeof value === 'boolean') return value ? 'true' : 'false';
  const numeric = typeof value === 'number' ? value : Number(value);
  if (!Number.isNaN(numeric) && `${value}`.trim() !== '') {
    const decimals = dataKey?.decimals;
    const text =
      typeof decimals === 'number' ? numeric.toFixed(decimals) : `${value}`;
    return dataKey?.units ? `${text} ${dataKey.units}` : text;
  }
  return typeof value === 'string' ? value : JSON.stringify(value);
}

/** `true`/`false` strings and booleans, used by the status dot renderer. */
export function isActiveValue(value: unknown): boolean {
  if (typeof value === 'boolean') return value;
  if (typeof value === 'string') return value.toLowerCase() === 'true';
  return false;
}

export function formatTimestamp(ts: number): string {
  if (!ts) return '—';
  return new Date(ts).toLocaleString();
}
