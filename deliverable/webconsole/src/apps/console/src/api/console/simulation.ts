import { apiCall } from '#/api/generated/client';

/**
 * S1 r2 九节点结果契约（PBI-001 r1 + PBI-004 r1）。
 *
 * 数据层只做两件事：完整校验 + 原值透传。
 * - 校验：坏响应（缺项/重复/越界/非法电压/check_node 不一致/run_id 缺失或格式错误）
 *   一律抛错拒绝，绝不把坏输出当成功交给页面（PBI-001/AC04）；
 * - 透传：buses 保留接口原值（展示层自行舍入，不能在这里提前四舍五入成两位小数），
 *   run_id / tool / algorithm / elapsed_ms 等收敛证据元数据原样交给页面（PBI-004/AC01）。
 */

/** UUID v4（RFC 4122）小写，服务端每次运行生成。 */
const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

export interface SimulationBusRow {
  id: number;
  vm_pu: number;
  va_degree?: number;
  voltage_kv: number;
  unit?: 'kV';
}

export interface SimulationSuccess {
  run_id: string;
  case_id: string;
  converged: true;
  f_hz: number;
  check_node: {
    bus_id: number;
    voltage_kv: number;
    unit: 'kV';
  };
  buses: SimulationBusRow[];
  tool?: string;
  algorithm?: string;
  base_mva?: number;
  elapsed_ms?: number;
}

export interface SimulationFailure {
  run_id?: string;
  case_id?: string;
  converged: false;
  error: string;
}

export type SimulationResult = SimulationFailure | SimulationSuccess;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isUuidV4(value: unknown): value is string {
  return typeof value === 'string' && UUID_V4_RE.test(value);
}

/** 业务失败（HTTP 200 但 converged=false）：错误信息原样透出，页面按「未收敛」渲染。 */
function parseFailure(value: Record<string, unknown>): SimulationFailure {
  const failure: SimulationFailure = {
    case_id: typeof value.case_id === 'string' ? value.case_id : undefined,
    converged: false,
    error:
      typeof value.error === 'string' && value.error.trim()
        ? value.error
        : '计算未收敛，请检查算例或联系后端同学',
  };
  if (isUuidV4(value.run_id)) failure.run_id = value.run_id;
  return failure;
}

/** 九节点行校验 + 原值透传：编号 1—9 各出现一次，电压为有限正数，单位未指定或 kV。 */
function parseBusRows(value: unknown): SimulationBusRow[] {
  if (!Array.isArray(value) || value.length !== 9)
    throw new Error('后端返回的九节点结果缺失或不完整，未展示结果');

  const seen = new Set<number>();
  const buses = value.map((row) => {
    if (!isRecord(row)) throw new Error('后端返回的节点行不是对象，未展示结果');
    const id = row.id;
    if (typeof id !== 'number' || !Number.isInteger(id) || id < 1 || id > 9)
      throw new Error(`后端返回的节点编号越界或类型错误（${String(id)}），未展示结果`);
    if (seen.has(id)) throw new Error(`后端返回的节点编号重复（Bus ${id}），未展示结果`);
    seen.add(id);
    const voltage = row.voltage_kv;
    if (typeof voltage !== 'number' || !Number.isFinite(voltage) || voltage <= 0)
      throw new Error(`后端返回的电压不是有限正数（Bus ${id}），未展示结果`);
    if (typeof row.vm_pu !== 'number' || !Number.isFinite(row.vm_pu))
      throw new Error(`后端返回的标幺电压不是有限数值（Bus ${id}），未展示结果`);
    if (row.unit !== undefined && row.unit !== 'kV')
      throw new Error(`后端返回的电压单位不是 kV（Bus ${id}），未展示结果`);
    // 原值透传（含可选字段），不在此层做任何舍入。
    return { ...row } as unknown as SimulationBusRow;
  });
  for (let id = 1; id <= 9; id++) {
    if (!seen.has(id)) throw new Error(`后端返回的九节点结果缺失 Bus ${id}，未展示结果`);
  }
  return buses;
}

function parseSuccess(value: Record<string, unknown>, caseId: string): SimulationSuccess {
  if (value.converged !== true)
    throw new Error('后端返回的 converged 标记不是布尔 true，未展示结果');
  if (!isUuidV4(value.run_id))
    throw new Error('后端返回的 run_id 缺失或不是 UUID v4 格式，已拒绝本次结果');
  if (value.case_id !== caseId)
    throw new Error('后端返回的算例标识与请求不符，未展示结果');
  if (value.f_hz !== 60)
    throw new Error('后端返回的系统频率不是固定 60 Hz，未展示结果');

  const buses = parseBusRows(value.buses);

  const node = value.check_node;
  if (
    !isRecord(node) ||
    node.bus_id !== 5 ||
    typeof node.voltage_kv !== 'number' ||
    !Number.isFinite(node.voltage_kv) ||
    node.unit !== 'kV'
  )
    throw new Error('后端返回的检查节点不正确，未展示结果');
  const bus5 = buses.find((bus) => bus.id === 5);
  if (!bus5 || node.voltage_kv !== bus5.voltage_kv)
    throw new Error('后端返回的检查节点电压与九节点表 Bus 5 不一致，未展示结果');

  // 页面契约保留既有 Bus 5 三键结构（bus_id/voltage_kv/unit），内核多出的
  // vm_pu 等字段不透出。就地规整响应对象而不是复制新建：响应由调用方（页面
  // 请求层）创建，这里只做收窄，避免多一层转手。
  for (const key of Object.keys(node)) {
    if (key !== 'bus_id' && key !== 'voltage_kv' && key !== 'unit') {
      delete node[key];
    }
  }

  return {
    run_id: value.run_id,
    case_id: caseId,
    converged: true,
    f_hz: 60,
    check_node: node as unknown as SimulationSuccess['check_node'],
    buses,
    tool: typeof value.tool === 'string' ? value.tool : undefined,
    algorithm: typeof value.algorithm === 'string' ? value.algorithm : undefined,
    base_mva: typeof value.base_mva === 'number' ? value.base_mva : undefined,
    elapsed_ms:
      typeof value.elapsed_ms === 'number' && Number.isInteger(value.elapsed_ms)
        ? value.elapsed_ms
        : undefined,
  };
}

function parseResult(value: unknown, caseId: string): SimulationResult {
  if (!isRecord(value)) throw new Error('后端返回的计算结果格式不正确');
  if (value.converged === false) return parseFailure(value);
  return parseSuccess(value, caseId);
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
