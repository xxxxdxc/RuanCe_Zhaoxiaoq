/**
 * Customers (CustomerController).
 *
 * The shape comes from the generated declaration; the page-facing type only narrows the
 * fields the console reads, so a rename on the server breaks the build here.
 */
import type { Customer as GeneratedCustomer } from '#/api/generated/schema';
import type { EntityType } from '#/enums';
import type { EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

/**
 * The document declares the ids as `{entityType: "CUSTOMER", id}` literals; the console
 * models them with its own `EntityId`, which the shared entity inputs expect.
 */
export type Customer = Omit<
  GeneratedCustomer,
  'id' | 'parentCustomerId' | 'tenantId'
> & {
  additionalInfo?: Record<string, any>;
  id?: EntityId<EntityType.CUSTOMER>;
  parentCustomerId?: EntityId<EntityType.CUSTOMER>;
  tenantId?: EntityId<EntityType.TENANT>;
};

export function getCustomerById(customerId: string) {
  return apiCall('get', '/api/customer/{customerId}', {
    params: { customerId },
  }) as Promise<Customer>;
}

export function getCustomers(pageLink: PageLink) {
  return apiCall('get', '/api/customers', {
    query: {
      page: pageLink.page ?? 0,
      pageSize: pageLink.pageSize ?? 10,
      textSearch: pageLink.textSearch,
      // The endpoint pins these five sort keys.
      sortProperty: pageLink.sortProperty as
        | 'city'
        | 'country'
        | 'createdTime'
        | 'email'
        | 'title'
        | undefined,
      sortOrder: pageLink.sortOrder,
    },
  }) as Promise<PageData<Customer>>;
}

export function saveCustomer(customer: Customer) {
  return apiCall('post', '/api/customer', {
    body: customer,
  }) as Promise<Customer>;
}

export function deleteCustomer(customerId: string): Promise<void> {
  return apiCall('delete', '/api/customer/{customerId}', {
    params: { customerId },
  }) as Promise<void>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteCustomers(customerIds: string[]) {
  const ids = [...new Set(customerIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteCustomer(id)));
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
