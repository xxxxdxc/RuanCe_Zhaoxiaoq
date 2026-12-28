import type {
  SimulationResult,
  SimulationSuccess,
} from '#/api/console/simulation';

import { onScopeDispose, ref, watch } from 'vue';

interface SimulationOptions {
  getSessionKey: () => string;
  runCase: (caseId: string, signal: AbortSignal) => Promise<SimulationResult>;
}

/** 失败类别：not-converged = 后端明确返回 converged=false；request = 请求/服务异常。 */
export type SimulationErrorKind = 'not-converged' | 'request';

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
    return '网络连接失败或后端服务异常，请检查后端服务与前端代理地址';
  }
  return value?.message || '仿真请求失败，请稍后重试';
}

export function useSimulation(options: SimulationOptions) {
  const running = ref(false);
  const result = ref<SimulationSuccess | null>(null);
  const error = ref<string | null>(null);
  const errorKind = ref<SimulationErrorKind | null>(null);
  let sequence = 0;
  let controller: AbortController | undefined;

  function reset() {
    ++sequence;
    controller?.abort();
    controller = undefined;
    running.value = false;
    result.value = null;
    error.value = null;
    errorKind.value = null;
  }

  // Never show a result from a previous account or a completed, stale request.
  watch(options.getSessionKey, reset, { flush: 'sync' });
  onScopeDispose(reset);

  async function run(caseId: string) {
    if (running.value) return;
    result.value = null;
    error.value = null;
    errorKind.value = null;
    const sessionKey = options.getSessionKey();
    if (!sessionKey) {
      error.value = '未登录，请先通过平台登录页登录后再运行仿真';
      errorKind.value = 'request';
      return;
    }
    running.value = true;
    const requestSequence = ++sequence;
    controller = new AbortController();
    try {
      const response = await options.runCase(caseId, controller.signal);
      if (
        requestSequence !== sequence ||
        sessionKey !== options.getSessionKey()
      )
        return;
      if (response.converged) result.value = response;
      else {
        // converged=false 是业务失败不是异常：错误文案原样保留，
        // 类别单独透出供页面区分「未收敛」与「服务异常」。
        error.value = response.error;
        errorKind.value = 'not-converged';
      }
    } catch (failure) {
      if (
        requestSequence !== sequence ||
        sessionKey !== options.getSessionKey()
      )
        return;
      error.value = describeError(failure);
      errorKind.value = 'request';
    } finally {
      if (requestSequence === sequence) {
        running.value = false;
        controller = undefined;
      }
    }
  }

  return { error, errorKind, reset, result, run, running };
}
