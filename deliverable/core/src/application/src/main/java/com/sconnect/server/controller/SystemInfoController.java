// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.common.util.DebugModeUtil;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.DashboardInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.SystemParams;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.qrCodeSettings.QRCodeConfig;
import com.sconnect.server.common.data.mobile.qrCodeSettings.QrCodeSettings;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.settings.UserSettings;
import com.sconnect.server.common.data.settings.UserSettingsType;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;
import com.sconnect.server.dao.mobile.QrCodeSettingService;
import com.sconnect.server.dao.trendz.TrendzSettingsService;
import com.sconnect.server.dao.wl.WhiteLabelingService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.model.UserPrincipal;
import com.sconnect.server.service.sync.versioncontrol.EntitiesVersionControlService;
import com.sconnect.server.service.translation.TranslationService;
import com.sconnect.server.utils.DebugModeRateLimitsConfig;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The build info and the development flag stay out of the published document; the
 * UI parameters do not, because the console calls {@code /api/system/params} on every
 * login to decide about the setup banner and the fullscreen mode.
 */
@RestController
@ScCoreComponent
@RequestMapping("/api")
@Slf4j
public class SystemInfoController extends BaseController {

    @Value("${security.user_token_access_enabled}")
    private boolean userTokenAccessEnabled;

    @Value("${scExpression.enabled:true}")
    private boolean scExpressionEnabled;

    @Value("${state.persistToTelemetry:false}")
    private boolean persistToTelemetry;

    @Value("${ui.dashboard.max_datapoints_limit}")
    private long maxDatapointsLimit;

    @Value("${debug.settings.default_duration:15}")
    private int defaultDebugDurationMinutes;

    @Value("${sql.query.key-filters-or-conditions.enabled:true}")
    private boolean keyFiltersOrConditionsEnabled;

    @Value("${sql.entity_data_query_nulls_order_strategy:default}")
    private String nullsOrderStrategy;

    @Value("${iot-hub.base-url:https://iot-hub.sconnect.io}")
    private String iotHubBaseUrl;

    private static final Set<String> ACCEPTED_NULLS_ORDER_STRATEGIES = Set.of("default", "nulls_first", "nulls_last");

    @Autowired(required = false)
    private BuildProperties buildProperties;

    @Autowired
    private Environment environment;

    @Autowired
    private EntitiesVersionControlService versionControlService;

    @Autowired
    private WhiteLabelingService whiteLabelingService;

    @Autowired
    private TranslationService translationService;

    @Autowired
    private QrCodeSettingService qrCodeSettingService;

    @Autowired
    private DebugModeRateLimitsConfig debugModeRateLimitsConfig;

    @Autowired
    private TrendzSettingsService trendzSettingsService;

    @Autowired
    private ScAiService scAiService;

    @Autowired
    private EdgeQueryService edgeQueryService;

    @PostConstruct
    public void init() {
        JsonNode info = buildInfoObject();
        log.info("System build info: {}", info);
    }

    @Hidden
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @RequestMapping(value = "/system/info", method = RequestMethod.GET)
    @ResponseBody
    public JsonNode getSystemVersionInfo() {
        return buildInfoObject();
    }

    @Hidden
    @RequestMapping(value = "/noauth/system/development", method = RequestMethod.GET)
    @ResponseBody
    public Boolean isDevelopment() {
        return environment.acceptsProfiles(Profiles.of("dev"));
    }

    @ApiOperation(value = "Get System Params (getSystemParams)",
            notes = "Returns the UI parameters of the current user: token access, fullscreen mode, " +
                    "the default dashboard and the other flags the console needs at login.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @RequestMapping(value = "/system/params", method = RequestMethod.GET)
    @ResponseBody
    public SystemParams getSystemParams() throws SconnectException {
        SystemParams systemParams = new SystemParams();
        SecurityUser currentUser = getCurrentUser();
        TenantId tenantId = currentUser.getTenantId();
        CustomerId customerId = currentUser.getCustomerId();
        MergedUserPermissions mergedUserPermissions = currentUser.getUserPermissions();
        systemParams.setUserTokenAccessEnabled(userTokenAccessEnabled);
        boolean forceFullscreen = isForceFullscreen(currentUser);
        if (forceFullscreen && (currentUser.isTenantAdmin() || currentUser.isCustomerUser())) {
            PageLink pageLink = new PageLink(100);
            PageData<DashboardInfo> dashboardsPageData = entityService.findUserEntities(tenantId, customerId, mergedUserPermissions, EntityType.DASHBOARD,
                    Operation.READ, null, pageLink, false, true);
            systemParams.setAllowedDashboardIds(dashboardsPageData.getData().stream().map(d -> d.getUuidId().toString()).collect(Collectors.toList()));
        } else {
            systemParams.setAllowedDashboardIds(Collections.emptyList());
        }
        systemParams.setEdgesSupportEnabled(edgesEnabled);
        if (currentUser.isTenantAdmin()) {
            systemParams.setHasRepository(versionControlService.getVersionControlSettings(tenantId) != null);
            systemParams.setScExpressionEnabled(scExpressionEnabled);
        } else {
            systemParams.setHasRepository(false);
            systemParams.setScExpressionEnabled(false);
        }
        if (currentUser.isTenantAdmin() || currentUser.isCustomerUser()) {
            systemParams.setPersistDeviceStateToTelemetry(persistToTelemetry);
            systemParams.setWhiteLabelingAllowed(whiteLabelingService.isWhiteLabelingAllowed(tenantId, customerId));
            if (currentUser.isTenantAdmin()) {
                systemParams.setCustomerWhiteLabelingAllowed(whiteLabelingService.isCustomerWhiteLabelingAllowed(tenantId));
            } else {
                systemParams.setCustomerWhiteLabelingAllowed(false);
            }
        } else {
            systemParams.setPersistDeviceStateToTelemetry(false);
            systemParams.setWhiteLabelingAllowed(false);
            systemParams.setCustomerWhiteLabelingAllowed(false);
        }
        UserSettings userSettings = userSettingsService.findUserSettings(currentUser.getTenantId(), currentUser.getId(), UserSettingsType.GENERAL);
        ObjectNode userSettingsNode = userSettings == null ? JacksonUtil.newObjectNode() : (ObjectNode) userSettings.getSettings();
        if (!userSettingsNode.has("openedMenuSections")) {
            userSettingsNode.set("openedMenuSections", JacksonUtil.newArrayNode());
        }
        systemParams.setUserSettings(userSettingsNode);
        systemParams.setMaxDatapointsLimit(maxDatapointsLimit);
        systemParams.setNullsOrderStrategy(ACCEPTED_NULLS_ORDER_STRATEGIES.contains(nullsOrderStrategy) ? nullsOrderStrategy : "default");
        systemParams.setEdgeQueryEnabled(edgeQueryService.isApiEnabled());
        if (!currentUser.isSystemAdmin()) {
            DefaultTenantProfileConfiguration tenantProfileConfiguration = tenantProfileCache.get(tenantId).getDefaultProfileConfiguration();
            systemParams.setMaxResourceSize(tenantProfileConfiguration.getMaxResourceSize());
            systemParams.setMaxDebugModeDurationMinutes(DebugModeUtil.getMaxDebugAllDuration(tenantProfileConfiguration.getMaxDebugModeDurationMinutes(), defaultDebugDurationMinutes));
            if (debugModeRateLimitsConfig.isRuleChainDebugPerTenantLimitsEnabled()) {
                systemParams.setRuleChainDebugPerTenantLimitsConfiguration(debugModeRateLimitsConfig.getRuleChainDebugPerTenantLimitsConfiguration());
            }
            if (debugModeRateLimitsConfig.isCalculatedFieldDebugPerTenantLimitsEnabled()) {
                systemParams.setCalculatedFieldDebugPerTenantLimitsConfiguration(debugModeRateLimitsConfig.getCalculatedFieldDebugPerTenantLimitsConfiguration());
            }
            if (debugModeRateLimitsConfig.isEventRateLimitsEnabled()) {
                systemParams.setIntegrationDebugPerTenantLimitsConfiguration(debugModeRateLimitsConfig.getIntegrationDebugPerTenantLimitsConfiguration());
                systemParams.setConverterDebugPerTenantLimitsConfiguration(debugModeRateLimitsConfig.getConverterDebugPerTenantLimitsConfiguration());
            }
            systemParams.setMaxArgumentsPerCF(tenantProfileConfiguration.getMaxArgumentsPerCF());
            systemParams.setMaxDataPointsPerRollingArg(tenantProfileConfiguration.getMaxDataPointsPerRollingArg());
            systemParams.setMinAllowedScheduledUpdateIntervalInSecForCF(tenantProfileConfiguration.getMinAllowedScheduledUpdateIntervalInSecForCF());
            systemParams.setMaxRelationLevelPerCfArgument(tenantProfileConfiguration.getMaxRelationLevelPerCfArgument());
            systemParams.setMaxRelatedEntitiesToReturnPerCfArgument(tenantProfileConfiguration.getMaxRelatedEntitiesToReturnPerCfArgument());
            systemParams.setMinAllowedDeduplicationIntervalInSecForCF(tenantProfileConfiguration.getMinAllowedDeduplicationIntervalInSecForCF());
            systemParams.setMinAllowedAggregationIntervalInSecForCF(tenantProfileConfiguration.getMinAllowedAggregationIntervalInSecForCF());
            systemParams.setIntermediateAggregationIntervalInSecForCF(tenantProfileConfiguration.getIntermediateAggregationIntervalInSecForCF());
        }
        systemParams.setAvailableLocales(translationService.getAvailableLocaleCodes(tenantId, customerId));
        systemParams.setIotHubBaseUrl(iotHubBaseUrl);
        systemParams.setMobileQrEnabled(Optional.ofNullable(qrCodeSettingService.getMergedQrCodeSettings(tenantId))
                .map(QrCodeSettings::getQrCodeConfig).map(QRCodeConfig::isShowOnHomePage)
                .orElse(false));
        systemParams.setAiEnabled(scAiService.isEnabled());
        systemParams.setAllowKeyFiltersOrConditions(keyFiltersOrConditionsEnabled);
        systemParams.setEdgeEnabled(true);
        systemParams.setTrendzEnabled(true);
        systemParams.setIntegrationsEnabled(true);
        systemParams.setSchedulerEnabled(true);
        systemParams.setReportingEnabled(true);
        systemParams.setCommunityGrantLicense(false);
        return systemParams;
    }

    private boolean isForceFullscreen(SecurityUser currentUser) {
        return UserPrincipal.Type.PUBLIC_ID.equals(currentUser.getUserPrincipal().getType()) ||
                (currentUser.getAdditionalInfo() != null &&
                        currentUser.getAdditionalInfo().has("defaultDashboardFullscreen") &&
                        currentUser.getAdditionalInfo().get("defaultDashboardFullscreen").booleanValue());
    }

    private JsonNode buildInfoObject() {
        ObjectNode infoObject = JacksonUtil.newObjectNode();
        if (buildProperties != null) {
            infoObject.put("version", buildProperties.getVersion());
            infoObject.put("artifact", buildProperties.getArtifact());
            infoObject.put("name", buildProperties.getName());
        } else {
            infoObject.put("version", "unknown");
        }
        infoObject.put("type", "PE");
        return infoObject;
    }

}
