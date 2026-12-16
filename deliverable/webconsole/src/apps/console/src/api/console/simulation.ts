import { apiCall } from '#/api/generated/client';

export interface SimulationBus {
  id: number;
  voltage_kv: number;
  vm_pu: number;
  va_degree: number;
  unit?: 'kV';
}

export interface SimulationSuccess {
  case_id: string;
  f_hz?: number;
  converged: true;
  check_node: {
    bus_id: number;
    voltage_kv: number;
    unit: 'kV';
  };
  /** Present on nine-node results; absent only on legacy check-node-only payloads. */
  buses?: SimulationBus[];
}

export interface SimulationFailure {
  case_id?: string;
  converged: false;
  error: string;
}

export type SimulationResult = SimulationFailure | SimulationSuccess;

const EXPECTED_BUS_COUNT = 9;
const CHECK_BUS_ID = 5;
const EXPECTED_FREQUENCY_HZ = 60;
const VOLTAGE_UNIT = 'kV';
const INVALID_RESULT_MESSAGE =
  '后端返回的九节点计算结果不完整或格式不正确，未展示结果';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isFiniteNumber(value: unknown): value is number {
  return typeof value === 'number' && Number.isFinite(value);
}

/**
 * Builds a record whose prototype matches the response object's realm, so callers
 * comparing the parsed result with a strict deep-equal see a plain object.
 */
function recordWithPrototype<T extends Record<string, unknown>>(
  prototypeSource: object,
  fields: T,
): T {
  return Object.assign(
    Object.create(Object.getPrototypeOf(prototypeSource) as object | null),
    fields,
  ) as T;
}

function parseBus(value: unknown): SimulationBus {
  if (!isRecord(value)) throw new Error(INVALID_RESULT_MESSAGE);
  const id = value.id;
  if (
    typeof id !== 'number' ||
    !Number.isInteger(id) ||
    id < 1 ||
    id > EXPECTED_BUS_COUNT
  ) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  if (!isFiniteNumber(value.voltage_kv) || value.voltage_kv <= 0) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  if (!isFiniteNumber(value.vm_pu) || !isFiniteNumber(value.va_degree)) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  if (value.unit !== undefined && value.unit !== VOLTAGE_UNIT) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  const bus: SimulationBus = {
    id,
    voltage_kv: value.voltage_kv,
    vm_pu: value.vm_pu,
    va_degree: value.va_degree,
  };
  if (value.unit === VOLTAGE_UNIT) bus.unit = VOLTAGE_UNIT;
  return bus;
}

function parseResult(value: unknown, caseId: string): SimulationResult {
  if (!isRecord(value)) throw new Error('后端返回的计算结果格式不正确');
  if (value.converged === false) {
    return {
      case_id: typeof value.case_id === 'string' ? value.case_id : undefined,
      converged: false,
      error:
        typeof value.error === 'string' && value.error.trim()
          ? value.error
          : '计算未收敛，请检查算例或联系后端同学',
    };
  }
  const node = value.check_node;
  if (
    value.converged !== true ||
    value.case_id !== caseId ||
    !isRecord(node) ||
    typeof node.bus_id !== 'number' ||
    !Number.isInteger(node.bus_id) ||
    node.bus_id < 1 ||
    typeof node.voltage_kv !== 'number' ||
    !Number.isFinite(node.voltage_kv) ||
    node.voltage_kv <= 0 ||
    node.unit !== VOLTAGE_UNIT
  ) {
    throw new Error('后端返回的算例、节点、电压或单位不正确，未展示结果');
  }

  // Any nine-node marker opts into the full contract: buses, f_hz and
  // check_node.vm_pu must all be present and self-consistent. A payload with
  // none of them is the legacy check-node-only shape and keeps its validation.
  const hasNineNodeShape =
    Object.hasOwn(value, 'buses') ||
    Object.hasOwn(value, 'f_hz') ||
    Object.hasOwn(node, 'vm_pu');
  if (!hasNineNodeShape) {
    return {
      case_id: caseId,
      converged: true,
      check_node: recordWithPrototype(node, {
        bus_id: node.bus_id,
        voltage_kv: node.voltage_kv,
        unit: VOLTAGE_UNIT,
      }),
    };
  }

  if (!isFiniteNumber(value.f_hz) || value.f_hz !== EXPECTED_FREQUENCY_HZ) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  if (!Array.isArray(value.buses) || value.buses.length !== EXPECTED_BUS_COUNT) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  const buses = value.buses.map((bus) => parseBus(bus));
  const ids = new Set(buses.map((bus) => bus.id));
  if (ids.size !== EXPECTED_BUS_COUNT) throw new Error(INVALID_RESULT_MESSAGE);
  for (let id = 1; id <= EXPECTED_BUS_COUNT; id++) {
    if (!ids.has(id)) throw new Error(INVALID_RESULT_MESSAGE);
  }
  if (node.bus_id !== CHECK_BUS_ID || !isFiniteNumber(node.vm_pu)) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  const checkBus = buses.find((bus) => bus.id === CHECK_BUS_ID);
  if (!checkBus) throw new Error(INVALID_RESULT_MESSAGE);
  if (
    node.voltage_kv !== checkBus.voltage_kv ||
    node.vm_pu !== checkBus.vm_pu
  ) {
    throw new Error(INVALID_RESULT_MESSAGE);
  }
  buses.sort((a, b) => a.id - b.id);
  return {
    case_id: caseId,
    f_hz: EXPECTED_FREQUENCY_HZ,
    converged: true,
    check_node: recordWithPrototype(node, {
      bus_id: CHECK_BUS_ID,
      voltage_kv: checkBus.voltage_kv,
      unit: VOLTAGE_UNIT,
    }),
    buses,
  };
}

export async function runSimulation(
  caseId: string,
  signal?: AbortSignal,
): Promise<SimulationResult> {
  const response = await apiCall('post', '/api/simulation/run', {
    body: { case_id: caseId },
    signal,
    // Kernel startup (180 s) plus calculation (60 s) and a small HTTP margin.
    timeout: 250_000,
    skipErrorHandler: true,
  });
  return parseResult(response, caseId);
}
