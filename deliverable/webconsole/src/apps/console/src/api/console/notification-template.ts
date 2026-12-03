/**
 * 通知模板(NotificationTemplate)接口
 * 契约参考:NotificationTemplateController.java
 */
import type {
  EntityType,
  NotificationDeliveryMethod,
  NotificationType,
} from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

export interface NotificationButtonConfig {
  enabled: boolean;
  text?: string;
  linkType?: 'DASHBOARD' | 'LINK';
  link?: string;
  dashboardId?: string;
  dashboardState?: string;
  setEntityIdInState?: boolean;
}

/** 单个投递方式的模板(DeliveryMethodNotificationTemplate) */
export interface DeliveryMethodNotificationTemplate {
  [key: string]: any;
  /** 正文 */
  body?: string;
  enabled?: boolean;
  method?: NotificationDeliveryMethod;
  /** 主题(WEB / EMAIL) */
  subject?: string;
  additionalConfig?: {
    icon?: { enabled: boolean; icon?: string; color?: string };
    actionButtonConfig?: NotificationButtonConfig;
    onClick?: NotificationButtonConfig;
  };
  button?: NotificationButtonConfig;
  themeColor?: string;
}

/** 模板配置(NotificationTemplateConfig) */
export interface NotificationTemplateConfig {
  /** 以投递方式为 key 的模板集合 */
  deliveryMethodsTemplates?: Partial<
    Record<NotificationDeliveryMethod, DeliveryMethodNotificationTemplate>
  >;
}

/** 通知模板(NotificationTemplate) */
export interface NotificationTemplate extends BaseData<EntityType.NOTIFICATION_TEMPLATE> {
  configuration?: NotificationTemplateConfig;
  name?: string;
  notificationType?: NotificationType;
  tenantId?: EntityId<EntityType.TENANT>;
}

/** 模板分页查询参数 */
export interface NotificationTemplateQuery extends PageLink {
  /**
   * 按通知类型过滤。文档把该查询参数声明为数组（服务端按逗号或重复参数绑定），
   * 单个值也接受，方便表单直接传一个枚举。
   */
  notificationTypes?: NotificationType | NotificationType[];
}

function notificationTypeList(
  value: NotificationTemplateQuery['notificationTypes'],
): NotificationType[] | undefined {
  if (value === undefined) return undefined;
  if (Array.isArray(value)) return value;
  // A form passes one enum value, possibly already comma-joined.
  return String(value).split(',') as NotificationType[];
}

/** 通知模板分页列表(GET /api/notification/templates) */
export function getNotificationTemplates(params: NotificationTemplateQuery) {
  return apiCall('get', '/api/notification/templates', {
    query: {
      page: params.page,
      pageSize: params.pageSize,
      sortOrder: params.sortOrder as never,
      sortProperty: params.sortProperty,
      textSearch: params.textSearch,
      notificationTypes: notificationTypeList(params.notificationTypes),
    },
  }) as Promise<PageData<NotificationTemplate>>;
}

/** 通知模板详情(GET /api/notification/template/{id}) */
export function getNotificationTemplateById(notificationTemplateId: string) {
  return apiCall('get', '/api/notification/template/{id}', {
    params: { id: notificationTemplateId },
  }) as Promise<NotificationTemplate>;
}

/** 保存通知模板(POST /api/notification/template,带 id 为更新) */
export function saveNotificationTemplate(template: NotificationTemplate) {
  return apiCall('post', '/api/notification/template', {
    body: template as never,
  }) as Promise<NotificationTemplate>;
}

/** 删除通知模板(DELETE /api/notification/template/{id}) */
export async function deleteNotificationTemplate(
  notificationTemplateId: string,
): Promise<void> {
  await apiCall('delete', '/api/notification/template/{id}', {
    params: { id: notificationTemplateId },
  });
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteNotificationTemplates(
  notificationTemplateIds: string[],
) {
  const ids = [...new Set(notificationTemplateIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteNotificationTemplate(id)),
  );
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
