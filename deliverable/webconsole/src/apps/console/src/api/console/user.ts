/**
 * 用户 / 账户相关接口
 * 契约参考:UserController.java
 */
import type { JwtPair, PageData, PageLink, ScUser } from '#/types/console';

import { apiCall } from '#/api/generated/client';

/** 用户详情(GET /api/user/{userId}) */
export function getUserById(userId: string) {
  return apiCall('get', '/api/user/{userId}', {
    params: { userId },
  }) as Promise<ScUser>;
}

/** 保存用户(POST /api/user,带 id 即更新);个人资料保存即更新自己 */
export function saveUser(user: ScUser, sendActivationMail = false) {
  return apiCall('post', '/api/user', {
    body: user as never,
    query: { sendActivationMail: sendActivationMail.toString() },
  }) as Promise<ScUser>;
}

/** 删除用户(DELETE /api/user/{userId}) */
export async function deleteUser(userId: string): Promise<void> {
  await apiCall('delete', '/api/user/{userId}', { params: { userId } });
}

/** 获取用户激活链接(GET /api/user/{userId}/activationLink,text/plain) */
export function getUserActivationLink(userId: string) {
  return apiCall('get', '/api/user/{userId}/activationLink', {
    params: { userId },
  }) as Promise<string>;
}

/** 用户激活链接信息(org.sconnect.server.common.data.UserActivationLink) */
export interface UserActivationLink {
  /** 链接有效期(毫秒) */
  ttlMs: number;
  /** 激活链接 URL */
  value: string;
}

/** 获取用户激活链接信息(GET /api/user/{userId}/activationLinkInfo,含 TTL) */
export function getUserActivationLinkInfo(userId: string) {
  return apiCall('get', '/api/user/{userId}/activationLinkInfo', {
    params: { userId },
  }) as Promise<UserActivationLink>;
}

/** 重新发送用户激活邮件。 */
export async function sendUserActivationEmail(email: string): Promise<void> {
  await apiCall('post', '/api/user/sendActivationMail', { query: { email } });
}

/** 启用或停用已激活用户的登录凭证。 */
export async function setUserCredentialsEnabled(
  userId: string,
  userCredentialsEnabled: boolean,
): Promise<void> {
  await apiCall('post', '/api/user/{userId}/userCredentialsEnabled', {
    params: { userId },
    query: { userCredentialsEnabled: userCredentialsEnabled.toString() },
  });
}

/** 租户管理员分页列表(GET /api/tenant/{tenantId}/users) */
export function getTenantAdmins(tenantId: string, pageLink: PageLink) {
  return apiCall('get', '/api/tenant/{tenantId}/users', {
    params: { tenantId },
    query: { ...pageLink },
  }) as Promise<PageData<ScUser>>;
}

/** 客户用户分页列表(GET /api/customer/{customerId}/users) */
export function getCustomerUsers(customerId: string, pageLink: PageLink) {
  return apiCall('get', '/api/customer/{customerId}/users', {
    params: { customerId },
    query: { ...pageLink },
  }) as Promise<PageData<ScUser>>;
}

/**
 * 用户分页列表(GET /api/userInfos/all)
 *
 * 控制器只发布了带分页的 /userInfos/all；/users 需要 userIds 参数，翻页调用会 400。
 * 收件人选择只需要 id/email/姓名，因此直接复用用户摘要视图。
 */
export function getUsers(pageLink: PageLink) {
  return apiCall('get', '/api/userInfos/all', {
    query: { ...pageLink },
  }) as Promise<
    PageData<Pick<ScUser, 'email' | 'firstName' | 'id' | 'lastName'>>
  >;
}

/** 告警受理人选择：查询当前用户可见的用户摘要。 */
export function getUserInfos(pageLink: PageLink) {
  return apiCall('get', '/api/users/info', {
    query: { ...pageLink },
  }) as Promise<
    PageData<Pick<ScUser, 'email' | 'firstName' | 'id' | 'lastName'>>
  >;
}

/** 获取指定用户的登录令牌(GET /api/user/{userId}/token)→ 以该用户身份登录 */
export function getUserToken(userId: string) {
  return apiCall('get', '/api/user/{userId}/token', {
    params: { userId },
  }) as Promise<JwtPair>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteUsers(userIds: string[]) {
  const ids = [...new Set(userIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteUser(id)));
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
