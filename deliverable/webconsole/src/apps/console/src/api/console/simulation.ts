import { apiCall } from '#/api/generated/client';

export interface SimulationSuccess {
  case_id: string;
  converged: true;
  check_node: {
    bus_id: number;
    voltage_kv: number;
    unit: 'kV';
  };
}

export interface SimulationFailure {
  case_id?: string;
  converged: false;
  error: string;
}

export type SimulationResult = SimulationFailure | SimulationSuccess;

// Temporary contract from feat/simulation-backend (0c90dd3). Remove this
// augmentation when the live backend's OpenAPI client is regenerated.
// Keep the generated paths.ts and schema.d.ts untouched.
declare module '#/api/generated/paths' {
  interface OpenApiPaths {
    '/api/simulation/run': {
      post: { body: { case_id: string }; response: unknown };
    };
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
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
    node.unit !== 'kV'
  )
    throw new Error('后端返回的算例、节点、电压或单位不正确，未展示结果');
  return {
    case_id: caseId,
    converged: true,
    check_node: {
      bus_id: node.bus_id,
      voltage_kv: node.voltage_kv,
      unit: 'kV',
    },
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
