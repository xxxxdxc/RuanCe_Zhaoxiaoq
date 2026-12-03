// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.api;

import com.google.common.util.concurrent.FutureCallback;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.dao.agent.AgentAppEventService;
import com.sconnect.server.dao.agent.AgentAppProfileService;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.dao.agent.AgentBulkActionService;
import com.sconnect.server.dao.agent.AgentProfileService;
import com.sconnect.server.dao.agent.AgentService;
import com.sconnect.server.dao.blob.BlobEntityService;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.report.ReportService;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.dao.role.RoleService;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.dao.secret.SecretService;

import java.util.Set;

/**
 * Created by ashvayka on 13.01.18.
 */
public interface ScPeContext {

    IntegrationService getIntegrationService();

    EntityGroupService getEntityGroupService();

    DashboardReportService getDashboardReportService();

    BlobEntityService getBlobEntityService();

    ReportTemplateService getReportTemplateService();

    ReportService getReportService();

    GroupPermissionService getGroupPermissionService();

    RoleService getRoleService();

    ConverterService getConverterService();

    SchedulerEventService getSchedulerEventService();

    SecretService getSecretService();

    AgentService getAgentService();

    AgentApplicationService getAgentApplicationService();

    AgentAppEventService getAgentAppEventService();

    AgentAppUnitService getAgentAppUnitService();

    AgentAppProfileService getAgentAppProfileService();

    AgentProfileService getAgentProfileService();

    AgentBulkActionService getAgentBulkActionService();

    DeviceGroupOtaPackageService getDeviceGroupOtaPackageService();

    EntityId getOwner(TenantId tenantId, EntityId entityId);

    void clearOwners(EntityId entityId);

    Set<EntityId> getChildOwners(TenantId tenantId, EntityId parentOwnerId);

    void changeDashboardOwner(TenantId tenantId, EntityId targetOwnerId, Dashboard dashboard) throws SconnectException;

    void changeUserOwner(TenantId tenantId, EntityId targetOwnerId, User user) throws SconnectException;

    void changeCustomerOwner(TenantId tenantId, EntityId targetOwnerId, Customer customer) throws SconnectException;

    void changeEntityViewOwner(TenantId tenantId, EntityId targetOwnerId, EntityView entityView) throws SconnectException;

    void changeAssetOwner(TenantId tenantId, EntityId targetOwnerId, Asset asset) throws SconnectException;

    void changeDeviceOwner(TenantId tenantId, EntityId targetOwnerId, Device device) throws SconnectException;

    void changeEntityOwner(TenantId tenantId, EntityId targetOwnerId, EntityId entityId) throws SconnectException;

    void pushToIntegration(IntegrationId integrationId, ScMsg scMsg, FutureCallback<Void> callback);

    void ack(ScMsg msg);

    boolean isLocalEntity(EntityId entityId);

    ScriptEngine createAttributesScriptEngine(ScriptLanguage scriptLang, String script);

}
