import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

export type OAuth2Platform = 'ANDROID' | 'IOS' | 'WEB';
export interface OAuth2BasicMapper {
  alwaysFullScreen?: boolean;
  customerNamePattern?: string;
  defaultDashboardName?: string;
  emailAttributeKey?: string;
  firstNameAttributeKey?: string;
  lastNameAttributeKey?: string;
  tenantNamePattern?: string;
  tenantNameStrategy?: 'CUSTOM' | 'DOMAIN' | 'EMAIL';
}
export interface OAuth2CustomMapper {
  password?: string;
  sendToken: boolean;
  url?: string;
  username?: string;
}
export interface OAuth2MapperConfig {
  activateUser: boolean;
  allowUserCreation: boolean;
  basic?: OAuth2BasicMapper;
  custom?: OAuth2CustomMapper;
  type: 'APPLE' | 'BASIC' | 'CUSTOM' | 'GITHUB';
}
export interface OAuth2Client extends BaseData<EntityType.OAUTH2_CLIENT> {
  accessTokenUri: string;
  additionalInfo: { [key: string]: unknown; providerName: string };
  authorizationUri: string;
  clientAuthenticationMethod: 'BASIC' | 'NONE' | 'POST';
  clientId: string;
  clientSecret: string;
  jwkSetUri?: string;
  loginButtonIcon?: string;
  loginButtonLabel: string;
  mapperConfig: OAuth2MapperConfig;
  platforms?: OAuth2Platform[];
  scope: string[];
  tenantId?: EntityId<EntityType.TENANT>;
  title: string;
  userInfoUri?: string;
  userNameAttributeName: string;
}
export interface OAuth2ClientInfo extends BaseData<EntityType.OAUTH2_CLIENT> {
  platforms?: OAuth2Platform[];
  providerName: string;
  title: string;
}
export interface OAuth2Template extends Omit<
  OAuth2Client,
  'additionalInfo' | 'id' | 'title'
> {
  additionalInfo?: unknown;
  comment?: string;
  helpLink?: string;
  id: { id: string };
  name: string;
  providerId: string;
}
export interface OAuth2Domain extends BaseData<EntityType.DOMAIN> {
  name: string;
  oauth2Enabled: boolean;
  propagateToEdge: boolean;
  tenantId?: EntityId<EntityType.TENANT>;
}
export interface OAuth2DomainInfo extends OAuth2Domain {
  oauth2ClientInfos?: (OAuth2ClientInfo | string)[];
}

export function getOAuth2Templates() {
  return apiCall('get', '/api/oauth2/config/template') as Promise<
    OAuth2Template[]
  >;
}
export function getOAuth2Clients(params: PageLink) {
  return apiCall('get', '/api/oauth2/client/infos', {
    query: params,
  }) as Promise<PageData<OAuth2ClientInfo>>;
}
export function getOAuth2Client(id: string) {
  return apiCall('get', '/api/oauth2/client/{id}', {
    params: { id },
  }) as Promise<OAuth2Client>;
}
export function saveOAuth2Client(client: OAuth2Client) {
  return apiCall('post', '/api/oauth2/client', {
    body: client as never,
  }) as Promise<OAuth2Client>;
}
export function deleteOAuth2Client(id: string): Promise<void> {
  return apiCall('delete', '/api/oauth2/client/{id}', { params: { id } });
}
export function getOAuth2LoginProcessingUrl() {
  return apiCall('get', '/api/oauth2/loginProcessingUrl') as Promise<string>;
}
export function getOAuth2Domains(params: PageLink) {
  return apiCall('get', '/api/domain/infos', { query: params }) as Promise<
    PageData<OAuth2DomainInfo>
  >;
}
export function getOAuth2Domain(id: string) {
  return apiCall('get', '/api/domain/info/{id}', {
    params: { id },
  }) as Promise<OAuth2DomainInfo>;
}
export function saveOAuth2Domain(domain: OAuth2Domain, clientIds?: string[]) {
  return apiCall('post', '/api/domain', {
    body: domain as never,
    query: {
      oauth2ClientIds: clientIds?.length ? clientIds : undefined,
    },
  }) as Promise<OAuth2Domain>;
}
export function updateDomainOAuth2Clients(
  id: string,
  clientIds: string[],
): Promise<void> {
  return apiCall('put', '/api/domain/{id}/oauth2Clients', {
    params: { id },
    body: clientIds as never,
  });
}
export function deleteOAuth2Domain(id: string): Promise<void> {
  return apiCall('delete', '/api/domain/{id}', { params: { id } });
}
