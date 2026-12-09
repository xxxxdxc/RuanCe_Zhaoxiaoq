import type { UserInfo } from '@vben/types';

import type { ScUser } from '#/types/console';

import type { AllowedPermissionsInfo } from '#/api/generated/schema';
import {
  hasSimulationPermission,
  SIMULATION_ENGINEER,
} from '#/utils/simulation-access';
import { requestClient } from '#/api/request';

/** 携带 SConnect 原始用户实体的 UserInfo */
export type ScUserInfo = UserInfo & { scUser: ScUser };

/**
 * 获取当前登录用户(GET /api/auth/user),并映射为 vben UserInfo
 */
export async function getUserInfoApi(): Promise<ScUserInfo> {
  const user = await requestClient.get<ScUser>('/auth/user');
  // Optional simulation capability must not make ordinary platform login fail.
  let simulationEngineer = false;
  if (['TENANT_ADMIN', 'CUSTOMER_USER'].includes(user.authority)) {
    try {
      const permissions = await requestClient.get<AllowedPermissionsInfo>(
        '/permissions/allowedPermissions',
        { timeout: 5000, skipErrorHandler: true },
      );
      simulationEngineer = hasSimulationPermission(user.authority, permissions);
    } catch (error) {
      const failure = error as {
        response?: { status?: number };
        message?: string;
      };
      // Keep authentication expiry, setup-required and session-switch handling intact.
      if (
        failure?.response?.status === 401 ||
        failure?.response?.status === 423 ||
        failure?.message === 'Session changed'
      )
        throw error;
      // Fail closed for simulation only; preserve the account's base authority.
    }
  }
  const realName =
    [user.firstName, user.lastName].filter(Boolean).join(' ') ||
    user.name ||
    user.email;
  return {
    avatar: user.additionalInfo?.avatar ?? '',
    desc: user.additionalInfo?.description ?? '',
    homePath: '/home',
    realName,
    roles: [
      user.authority,
      ...(simulationEngineer ? [SIMULATION_ENGINEER] : []),
    ],
    scUser: user,
    token: '',
    userId: user.id?.id ?? '',
    username: user.email,
  };
}
