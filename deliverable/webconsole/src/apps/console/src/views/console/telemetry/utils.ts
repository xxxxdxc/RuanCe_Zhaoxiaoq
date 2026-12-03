import type { AttributeData, TelemetryValue } from '#/api/console/telemetry';
import type { SubscriptionData } from '#/types/ws';

import { AttributeValueType, inferAttributeValueType } from '#/enums';

/** 首包为快照，后续只包含变动的键；时间戳 0 表示删除。 */
export function mergeTelemetry(
  previous: AttributeData[],
  data: SubscriptionData,
) {
  const rows = new Map(previous.map((row) => [row.key, row]));
  for (const [key, points] of Object.entries(data)) {
    const point = points[0];
    if (!point) continue;
    const [lastUpdateTs, value] = point;
    if (lastUpdateTs === 0) rows.delete(key);
    else if (lastUpdateTs >= (rows.get(key)?.lastUpdateTs ?? 0)) {
      rows.set(key, { key, value, lastUpdateTs });
    }
  }
  return [...rows.values()];
}

/**
 * The REST layer serialises every telemetry and attribute value as a string
 * (`{"ts":..., "value":"42"}`), so `typeof value` alone would label every
 * numeric key as String. Values that parse as a JSON scalar or object get their
 * real type back; anything else stays String.
 */
function parseJsonScalar(value: string): unknown {
  const trimmed = value.trim();
  if (trimmed === '') return undefined;
  if (trimmed === 'true') return true;
  if (trimmed === 'false') return false;
  if (/^-?\d+$/.test(trimmed)) {
    const parsed = Number(trimmed);
    return Number.isSafeInteger(parsed) ? parsed : undefined;
  }
  if (/^-?\d*\.\d+(?:e[-+]?\d+)?$/i.test(trimmed)) return Number(trimmed);
  const isObject = trimmed.startsWith('{') && trimmed.endsWith('}');
  const isArray = trimmed.startsWith('[') && trimmed.endsWith(']');
  if (isObject || isArray) {
    try {
      return JSON.parse(trimmed);
    } catch {
      return undefined;
    }
  }
  return undefined;
}

export function getAttributeValueType(value: TelemetryValue) {
  if (value === null) return AttributeValueType.JSON;
  if (typeof value === 'string') {
    const parsed = parseJsonScalar(value);
    return parsed === undefined
      ? AttributeValueType.STRING
      : inferAttributeValueType(parsed);
  }
  return inferAttributeValueType(value);
}

export function formatTelemetryValue(
  value: TelemetryValue,
  pretty = false,
): string {
  return typeof value === 'string'
    ? value
    : JSON.stringify(value, null, pretty ? 2 : undefined);
}
