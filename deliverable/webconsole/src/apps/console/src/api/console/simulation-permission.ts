import type { EntityGroupInfo, Role } from '#/api/generated/schema';

import { apiCall } from '#/api/generated/client';

const ROLE_NAME = '仿真工程师';
const ZERO_ID = '00000000-0000-0000-0000-000000000000';

export function findSimulationGrantUsers(
  search: string,
  page = 0,
  signal?: AbortSignal,
) {
  return apiCall('get', '/api/userInfos/all', {
    query: {
      pageSize: 20,
      page,
      textSearch: search || undefined,
      includeCustomers: true,
      sortProperty: 'email',
      sortOrder: 'ASC',
    },
    signal,
    skipErrorHandler: true,
  });
}

function checkRole(role: Role) {
  const permissions = role.permissions as Record<string, unknown> | null;
  const excluded = role.excludedPermissions as Record<string, unknown> | null;
  const operations = permissions?.SIMULATION;
  if (
    role.type !== 'GENERIC' ||
    !permissions ||
    Object.keys(permissions).length !== 1 ||
    !Array.isArray(operations) ||
    operations.length !== 1 ||
    operations[0] !== 'WRITE' ||
    (excluded && Object.keys(excluded).length)
  ) {
    throw new Error(
      '已有同名角色的权限与仿真授权不一致，已停止；请管理员检查，未覆盖已有角色',
    );
  }
}

/** Uses a dedicated group per account; never modifies an existing role or broad group. */
export async function grantSimulationPermission(
  userId: string,
  signal?: AbortSignal,
) {
  const options = { signal, skipErrorHandler: true };
  const active = () => signal?.throwIfAborted();
  active();
  const operator = await apiCall('get', '/api/auth/user', options);
  if (operator.authority !== 'TENANT_ADMIN' || !operator.tenantId?.id) {
    throw new Error('仅租户管理员可通过此入口授权');
  }
  active();
  const target = await apiCall('get', '/api/user/{userId}', {
    params: { userId },
    ...options,
  });
  if (
    target.tenantId?.id !== operator.tenantId.id ||
    target.id?.id !== userId ||
    !['TENANT_ADMIN', 'CUSTOMER_USER'].includes(target.authority)
  ) {
    throw new Error('只能给当前租户内的租户管理员或客户账号授予仿真权限');
  }
  const owner =
    target.customerId?.id && target.customerId.id !== ZERO_ID
      ? { entityType: 'CUSTOMER' as const, id: target.customerId.id }
      : { entityType: 'TENANT' as const, id: operator.tenantId.id };

  // Find the tenant-owned role. Do not accidentally reuse a customer's role.
  const matches: Role[] = [];
  for (let page = 0; ; page++) {
    active();
    const roles = await apiCall('get', '/api/roles', {
      query: { pageSize: '100', page: String(page), textSearch: ROLE_NAME },
      ...options,
    });
    matches.push(
      ...(roles.data ?? []).filter(
        (role) =>
          role.name === ROLE_NAME &&
          role.tenantId?.id === operator.tenantId!.id &&
          (!role.customerId?.id || role.customerId.id === ZERO_ID),
      ),
    );
    if (!roles.hasNext) break;
  }
  if (matches.length > 1)
    throw new Error('发现多个同名仿真角色，请管理员检查后重试');
  let role = matches[0];
  if (role) checkRole(role);
  else {
    active();
    role = await apiCall('post', '/api/role', {
      body: {
        name: ROLE_NAME,
        type: 'GENERIC',
        permissions: { SIMULATION: ['WRITE'] },
      },
      ...options,
    });
    checkRole(role);
  }
  if (!role.id?.id)
    throw new Error('后端未返回角色ID，已停止；可重试检查已有配置');

  const groupName = `仿真授权-${userId}`;
  const groups: EntityGroupInfo[] = [];
  for (let page = 0; ; page++) {
    active();
    const response = await apiCall(
      'get',
      '/api/entityGroups/{ownerType}/{ownerId}/{groupType}',
      {
        params: {
          ownerType: owner.entityType,
          ownerId: owner.id,
          groupType: 'USER',
        },
        query: { pageSize: '100', page: String(page), textSearch: groupName },
        ...options,
      },
    );
    groups.push(
      ...(response.data ?? []).filter((group) => group.name === groupName),
    );
    if (!response.hasNext) break;
  }
  if (groups.length > 1)
    throw new Error('发现多个同名授权用户组，请管理员检查');
  let group = groups[0];
  if (!group) {
    active();
    group = await apiCall('post', '/api/entityGroup', {
      body: { name: groupName, type: 'USER', ownerId: owner },
      ...options,
    });
  }
  const groupId = group.id?.id;
  const info = group.additionalInfo as { isPublic?: boolean } | null;
  if (
    !groupId ||
    group.type !== 'USER' ||
    group.groupAll ||
    info?.isPublic ||
    group.ownerId?.id !== owner.id ||
    group.ownerId?.entityType !== owner.entityType
  ) {
    throw new Error('授权用户组归属或配置异常，已停止；未向该组添加用户');
  }

  // Reusing a group must not grant permissions to someone other than the selected user.
  let alreadyMember = false;
  for (let page = 0; ; page++) {
    active();
    const members = await apiCall(
      'get',
      '/api/entityGroup/{entityGroupId}/users',
      {
        params: { entityGroupId: groupId },
        query: { pageSize: 100, page },
        ...options,
      },
    );
    for (const member of members.data ?? []) {
      if (member.id?.id !== userId)
        throw new Error('同名授权组中存在其他账号，已停止，未更改组权限');
      alreadyMember = true;
    }
    if (!members.hasNext) break;
  }
  active();
  const bindings = await apiCall(
    'get',
    '/api/userGroup/{userGroupId}/groupPermissions',
    {
      params: { userGroupId: groupId },
      ...options,
    },
  );
  if (
    bindings.some(
      (binding) =>
        binding.roleId.id !== role.id!.id ||
        (binding.entityGroupId?.id && binding.entityGroupId.id !== ZERO_ID) ||
        binding.public,
    )
  ) {
    throw new Error('同名授权组已有其他权限配置，已停止；未向该组添加用户');
  }
  if (!bindings.length) {
    active();
    await apiCall('post', '/api/groupPermission', {
      body: {
        userGroupId: { id: groupId, entityType: 'ENTITY_GROUP' },
        roleId: { id: role.id.id, entityType: 'ROLE' },
        public: false,
      },
      ...options,
    });
  }
  if (!alreadyMember) {
    active();
    await apiCall('post', '/api/entityGroup/{entityGroupId}/addEntities', {
      params: { entityGroupId: groupId },
      body: [userId],
      ...options,
    });
  }
  active();
  // Check the actual stored membership and binding; do not claim execution permission was tested.
  const finalGroups = await apiCall(
    'get',
    '/api/entityGroups/{entityType}/{entityId}',
    {
      params: { entityType: 'USER', entityId: userId },
      ...options,
    },
  );
  active();
  const finalBindings = await apiCall(
    'get',
    '/api/userGroup/{userGroupId}/groupPermissions',
    {
      params: { userGroupId: groupId },
      ...options,
    },
  );
  if (
    !finalGroups.some((id) => id.id === groupId) ||
    !finalBindings.some((binding) => binding.roleId.id === role.id!.id)
  ) {
    throw new Error(
      '授权记录未确认完成，请重试或联系管理员检查；不要视为授权成功',
    );
  }
  return {
    email: target.email,
    roleId: role.id.id,
    groupId,
    alreadyGranted: alreadyMember && bindings.length > 0,
  };
}
