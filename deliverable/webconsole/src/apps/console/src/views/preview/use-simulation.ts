import type {
  SimulationResult,
  SimulationSuccess,
} from '#/api/console/simulation';

import { onScopeDispose, ref, watch } from 'vue';

interface SimulationOptions {
  getSessionKey: () => string;
  runCase: (caseId: string, signal: AbortSignal) => Promise<SimulationResult>;
}

function describeError(failure: unknown): string {
  const value = failure as {
    code?: string;
    message?: string;
    response?: { status?: number };
  } | null;
  const status = value?.response?.status;
  if (status === 401) return '登录已失效，请重新登录后运行仿真';
  if (status === 403)
    return '当前账号没有仿真权限，请联系管理员分配 SIMULATION:WRITE';
  if (status === 404) return '仿真接口或算例不存在，请确认后端版本与算例标识';
  if (status === 400) return '仿真请求参数不正确，请核对算例标识';
  if (status && status >= 500) return '后端服务异常，请检查仿真内核日志后重试';
  if (value?.code === 'ECONNABORTED' || value?.code === 'ETIMEDOUT') {
    return '仿真请求超时，请确认后端内核是否就绪后重试';
  }
  if (value?.code === 'ERR_NETWORK' || (value?.code && !status)) {
    return '网络连接失败，请检查后端服务和前端代理地址';
  }
  return value?.message || '仿真请求失败，请稍后重试';
}

const ELAPSED_TICK_MS = 50;

/** Monotonic clock when available (browsers); falls back for bare JS runtimes. */
function monotonicNow(): number {
  if (typeof performance !== 'undefined' && typeof performance.now === 'function')
    return performance.now();
  return Date.now();
}

export function useSimulation(options: SimulationOptions) {
  const running = ref(false);
  const result = ref<SimulationSuccess | null>(null);
  const error = ref<string | null>(null);
  // Frontend elapsed time of the current/last run, in milliseconds. Starts at
  // zero for each request, ticks while waiting, and freezes at the terminal state.
  const elapsedMs = ref<number | null>(null);
  let sequence = 0;
  let controller: AbortController | undefined;
  let ticker: ReturnType<typeof setInterval> | undefined;

  function stopTicker() {
    if (ticker !== undefined) {
      clearInterval(ticker);
      ticker = undefined;
    }
  }

  function reset() {
    ++sequence;
    controller?.abort();
    controller = undefined;
    stopTicker();
    running.value = false;
    result.value = null;
    error.value = null;
    elapsedMs.value = null;
  }

  // Never show a result from a previous account or a completed, stale request.
  watch(options.getSessionKey, reset, { flush: 'sync' });
  onScopeDispose(reset);

  async function run(caseId: string) {
    if (running.value) return;
    result.value = null;
    error.value = null;
    stopTicker();
    elapsedMs.value = null;
    const sessionKey = options.getSessionKey();
    if (!sessionKey) {
      error.value = '未登录，请先通过平台登录页登录后再运行仿真';
      return;
    }
    running.value = true;
    const requestSequence = ++sequence;
    controller = new AbortController();
    const startedAt = monotonicNow();
    elapsedMs.value = 0;
    if (typeof setInterval === 'function') {
      ticker = setInterval(() => {
        if (requestSequence !== sequence) return;
        elapsedMs.value = Math.max(0, monotonicNow() - startedAt);
      }, ELAPSED_TICK_MS);
    }
    const freezeElapsed = () => {
      if (requestSequence !== sequence) return;
      stopTicker();
      elapsedMs.value = Math.max(0, monotonicNow() - startedAt);
    };
    try {
      const response = await options.runCase(caseId, controller.signal);
      if (
        requestSequence !== sequence ||
        sessionKey !== options.getSessionKey()
      )
        return;
      freezeElapsed();
      if (response.converged) result.value = response;
      else error.value = response.error;
    } catch (failure) {
      if (
        requestSequence !== sequence ||
        sessionKey !== options.getSessionKey()
      )
        return;
      freezeElapsed();
      error.value = describeError(failure);
    } finally {
      if (requestSequence === sequence) {
        running.value = false;
        controller = undefined;
      }
    }
  }

  return { elapsedMs, error, reset, result, run, running };
}
