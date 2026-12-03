// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import com.sconnect.server.common.data.trendz.TrendzSettings;

import java.util.List;
import java.util.Set;

@Data
public class SystemParams {
    boolean userTokenAccessEnabled;
    List<String> allowedDashboardIds;
    boolean edgesSupportEnabled;
    boolean hasRepository;
    boolean scExpressionEnabled;
    boolean persistDeviceStateToTelemetry;
    JsonNode userSettings;
    long maxDatapointsLimit;
    long maxResourceSize;
    boolean whiteLabelingAllowed;
    boolean customerWhiteLabelingAllowed;
    Set<String> availableLocales;
    boolean mobileQrEnabled;
    int maxDebugModeDurationMinutes;
    String ruleChainDebugPerTenantLimitsConfiguration;
    String integrationDebugPerTenantLimitsConfiguration;
    String converterDebugPerTenantLimitsConfiguration;
    String calculatedFieldDebugPerTenantLimitsConfiguration;
    long maxArgumentsPerCF;
    long maxDataPointsPerRollingArg;
    int minAllowedScheduledUpdateIntervalInSecForCF;
    int maxRelationLevelPerCfArgument;
    int maxRelatedEntitiesToReturnPerCfArgument;
    long minAllowedDeduplicationIntervalInSecForCF;
    long minAllowedAggregationIntervalInSecForCF;
    long intermediateAggregationIntervalInSecForCF;
    boolean aiEnabled;
    TrendzSettings trendzSettings;
    boolean allowKeyFiltersOrConditions;
    String nullsOrderStrategy;
    boolean edgeQueryEnabled;
    String iotHubBaseUrl;
    boolean edgeEnabled;
    boolean trendzEnabled;
    boolean integrationsEnabled;
    boolean schedulerEnabled;
    boolean reportingEnabled;
    boolean isCommunityGrantLicense;
}
