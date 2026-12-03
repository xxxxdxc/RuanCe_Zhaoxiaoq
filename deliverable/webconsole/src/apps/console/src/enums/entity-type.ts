/**
 * 实体类型(对应后端 org.sconnect.server.common.data.EntityType)
 */
import { $t } from '@vben/locales';

export enum EntityType {
  ADMIN_SETTINGS = 'ADMIN_SETTINGS',
  AI_MODEL = 'AI_MODEL',
  ALARM = 'ALARM',
  API_KEY = 'API_KEY',
  API_USAGE_STATE = 'API_USAGE_STATE',
  ASSET = 'ASSET',
  ASSET_PROFILE = 'ASSET_PROFILE',
  CALCULATED_FIELD = 'CALCULATED_FIELD',
  CONVERTER = 'CONVERTER',
  CUSTOMER = 'CUSTOMER',
  DASHBOARD = 'DASHBOARD',
  DEVICE = 'DEVICE',
  DEVICE_PROFILE = 'DEVICE_PROFILE',
  DOMAIN = 'DOMAIN',
  EDGE = 'EDGE',
  ENTITY_VIEW = 'ENTITY_VIEW',
  INTEGRATION = 'INTEGRATION',
  JOB = 'JOB',
  MOBILE_APP = 'MOBILE_APP',
  MOBILE_APP_BUNDLE = 'MOBILE_APP_BUNDLE',
  NOTIFICATION = 'NOTIFICATION',
  NOTIFICATION_REQUEST = 'NOTIFICATION_REQUEST',
  NOTIFICATION_RULE = 'NOTIFICATION_RULE',
  NOTIFICATION_TARGET = 'NOTIFICATION_TARGET',
  NOTIFICATION_TEMPLATE = 'NOTIFICATION_TEMPLATE',
  OAUTH2_CLIENT = 'OAUTH2_CLIENT',
  OTA_PACKAGE = 'OTA_PACKAGE',
  QUEUE = 'QUEUE',
  QUEUE_STATS = 'QUEUE_STATS',
  RPC = 'RPC',
  RULE_CHAIN = 'RULE_CHAIN',
  RULE_NODE = 'RULE_NODE',
  SC_RESOURCE = 'SC_RESOURCE',
  TENANT = 'TENANT',
  TENANT_PROFILE = 'TENANT_PROFILE',
  USER = 'USER',
  WIDGET_TYPE = 'WIDGET_TYPE',
  WIDGETS_BUNDLE = 'WIDGETS_BUNDLE',
  // The types below are what the core knows and the pages deal with; they had no enum
  // constant, so pages that need them (reports, schedules, groups, roles) wrote the string
  // literal by hand and the compiler could not notice a typo.
  ENTITY_GROUP = 'ENTITY_GROUP',
  SCHEDULER_EVENT = 'SCHEDULER_EVENT',
  BLOB_ENTITY = 'BLOB_ENTITY',
  REPORT_TEMPLATE = 'REPORT_TEMPLATE',
  REPORT = 'REPORT',
  ROLE = 'ROLE',
  GROUP_PERMISSION = 'GROUP_PERMISSION',
  SECRET = 'SECRET',
  AGENT = 'AGENT',
  AGENT_APPLICATION = 'AGENT_APPLICATION',
  AGENT_APP_EVENT = 'AGENT_APP_EVENT',
  AGENT_APP_UNIT = 'AGENT_APP_UNIT',
  AGENT_APP_PROFILE = 'AGENT_APP_PROFILE',
  AGENT_PROFILE = 'AGENT_PROFILE',
  AGENT_BULK_ACTION = 'AGENT_BULK_ACTION',
}

/** 实体类型 → 显示文案映射(每次调用重新取 $t,以跟随语言切换) */
export function entityTypeLabelMap(): Record<string, string> {
  return {
    [EntityType.TENANT]: $t('console.entityType.TENANT'),
    [EntityType.CUSTOMER]: $t('console.entityType.CUSTOMER'),
    [EntityType.USER]: $t('console.entityType.USER'),
    [EntityType.DASHBOARD]: $t('console.entityType.DASHBOARD'),
    [EntityType.ASSET]: $t('console.entityType.ASSET'),
    [EntityType.DEVICE]: $t('console.entityType.DEVICE'),
    [EntityType.ALARM]: $t('console.entityType.ALARM'),
    [EntityType.RULE_CHAIN]: $t('console.entityType.RULE_CHAIN'),
    [EntityType.RULE_NODE]: $t('console.entityType.RULE_NODE'),
    [EntityType.ENTITY_VIEW]: $t('console.entityType.ENTITY_VIEW'),
    [EntityType.WIDGET_TYPE]: $t('console.entityType.WIDGET_TYPE'),
    [EntityType.WIDGETS_BUNDLE]: $t('console.entityType.WIDGETS_BUNDLE'),
    [EntityType.TENANT_PROFILE]: $t('console.entityType.TENANT_PROFILE'),
    [EntityType.ASSET_PROFILE]: $t('console.entityType.ASSET_PROFILE'),
    [EntityType.DEVICE_PROFILE]: $t('console.entityType.DEVICE_PROFILE'),
    [EntityType.API_USAGE_STATE]: $t('console.entityType.API_USAGE_STATE'),
    [EntityType.SC_RESOURCE]: $t('console.entityType.SC_RESOURCE'),
    [EntityType.OTA_PACKAGE]: $t('console.entityType.OTA_PACKAGE'),
    [EntityType.EDGE]: $t('console.entityType.EDGE'),
    [EntityType.RPC]: $t('console.entityType.RPC'),
    [EntityType.QUEUE]: $t('console.entityType.QUEUE'),
    [EntityType.NOTIFICATION_TARGET]: $t('console.entityType.NOTIFICATION_TARGET'),
    [EntityType.NOTIFICATION_TEMPLATE]: $t(
      'console.entityType.NOTIFICATION_TEMPLATE',
    ),
    [EntityType.NOTIFICATION_REQUEST]: $t('console.entityType.NOTIFICATION_REQUEST'),
    [EntityType.NOTIFICATION_RULE]: $t('console.entityType.NOTIFICATION_RULE'),
    [EntityType.NOTIFICATION]: $t('console.entityType.NOTIFICATION'),
    [EntityType.QUEUE_STATS]: $t('console.entityType.QUEUE_STATS'),
    [EntityType.OAUTH2_CLIENT]: $t('console.entityType.OAUTH2_CLIENT'),
    [EntityType.DOMAIN]: $t('console.entityType.DOMAIN'),
    [EntityType.MOBILE_APP]: $t('console.entityType.MOBILE_APP'),
    [EntityType.MOBILE_APP_BUNDLE]: $t('console.entityType.MOBILE_APP_BUNDLE'),
    [EntityType.CALCULATED_FIELD]: $t('console.entityType.CALCULATED_FIELD'),
    [EntityType.JOB]: $t('console.entityType.JOB'),
    [EntityType.ADMIN_SETTINGS]: $t('console.entityType.ADMIN_SETTINGS'),
    [EntityType.AI_MODEL]: $t('console.entityType.AI_MODEL'),
    [EntityType.API_KEY]: $t('console.entityType.API_KEY'),
  };
}

/** 实体类型 → 显示文案(未配置的类型原样返回) */
export function entityTypeLabel(value?: EntityType | string): string {
  if (!value) return '';
  return entityTypeLabelMap()[value as EntityType] ?? value;
}

/** 实体类型下拉选项(label 取多语言文案) */
export function entityTypeOptions(): Array<{
  label: string;
  value: EntityType;
}> {
  const data = entityTypeLabelMap();
  return (Object.keys(data) as EntityType[]).map((value) => ({
    label: data[value] ?? value,
    value,
  }));
}
