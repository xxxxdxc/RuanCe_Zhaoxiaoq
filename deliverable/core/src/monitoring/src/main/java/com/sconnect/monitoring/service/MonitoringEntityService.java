// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.monitoring.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.RegexUtils;
import com.sconnect.monitoring.client.ScClient;
import com.sconnect.monitoring.config.integration.IntegrationMonitoringConfig;
import com.sconnect.monitoring.config.integration.IntegrationMonitoringTarget;
import com.sconnect.monitoring.config.transport.DeviceConfig;
import com.sconnect.monitoring.config.transport.TransportMonitoringConfig;
import com.sconnect.monitoring.config.transport.TransportMonitoringTarget;
import com.sconnect.monitoring.config.transport.TransportType;
import com.sconnect.monitoring.util.ResourceUtils;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.DashboardInfo;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.DeviceProfileType;
import com.sconnect.server.common.data.DeviceTransportType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.cf.configuration.Argument;
import com.sconnect.server.common.data.cf.configuration.ArgumentType;
import com.sconnect.server.common.data.cf.configuration.ReferencedEntityKey;
import com.sconnect.server.common.data.cf.configuration.ScriptCalculatedFieldConfiguration;
import com.sconnect.server.common.data.cf.configuration.TimeSeriesOutput;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.device.credentials.lwm2m.LwM2MBootstrapClientCredentials;
import com.sconnect.server.common.data.device.credentials.lwm2m.LwM2MDeviceCredentials;
import com.sconnect.server.common.data.device.credentials.lwm2m.NoSecBootstrapClientCredential;
import com.sconnect.server.common.data.device.credentials.lwm2m.NoSecClientCredential;
import com.sconnect.server.common.data.device.data.DefaultDeviceConfiguration;
import com.sconnect.server.common.data.device.data.DefaultDeviceTransportConfiguration;
import com.sconnect.server.common.data.device.data.DeviceData;
import com.sconnect.server.common.data.device.data.Lwm2mDeviceTransportConfiguration;
import com.sconnect.server.common.data.device.profile.DefaultDeviceProfileConfiguration;
import com.sconnect.server.common.data.device.profile.DefaultDeviceProfileTransportConfiguration;
import com.sconnect.server.common.data.device.profile.DeviceProfileData;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.rule.RuleChainMetaData;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.common.data.security.DeviceCredentials;
import com.sconnect.server.common.data.security.DeviceCredentialsType;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.group.EntityGroupInfo;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.User;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.sconnect.monitoring.service.BaseHealthChecker.TEST_CF_TELEMETRY_KEY;
import static com.sconnect.monitoring.service.BaseHealthChecker.TEST_TELEMETRY_KEY;

@Service
@Slf4j
@RequiredArgsConstructor
public class MonitoringEntityService {

    private static final String DASHBOARD_TITLE = "[Monitoring] Cloud monitoring";
    private static final String DASHBOARD_RESOURCE_PATH = "dashboard_cloud_monitoring.json";
    private static final String ENTITY_GROUP_PUBLIC_DASHBOARDS_NAME = "[Monitoring] Public dashboards";
    private static final String ENTITY_GROUP_PUBLIC_ASSETS_NAME = "[Monitoring] Public assets";

    private final ScClient scClient;

    @Value("${monitoring.calculated_fields.enabled:true}")
    private boolean calculatedFieldsMonitoringEnabled;

    DashboardId dashboardId = null;

    public void checkEntities() {
        RuleChain ruleChain = scClient.getRuleChains(RuleChainType.CORE, new PageLink(10)).getData().stream()
                .filter(RuleChain::isRoot)
                .findFirst().orElseThrow();
        RuleChainId ruleChainId = ruleChain.getId();

        JsonNode ruleChainDescriptor = ResourceUtils.getResource("rule_chain.json");
        List<String> attributeKeys = scClient.getAttributeKeys(ruleChainId);
        Map<String, String> attributes = scClient.getAttributeKvEntries(ruleChainId, attributeKeys).stream()
                .collect(Collectors.toMap(KvEntry::getKey, KvEntry::getValueAsString));

        int currentVersion = Integer.parseInt(attributes.getOrDefault("version", "0"));
        int newVersion = ruleChainDescriptor.get("version").asInt();
        if (currentVersion == newVersion) {
            log.debug("Not updating rule chain, version is the same ({})", currentVersion);
        } else {
            log.info("Updating rule chain '{}' from version {} to {}", ruleChain.getName(), currentVersion, newVersion);

            String metadataJson = RegexUtils.replace(ruleChainDescriptor.get("metadata").toString(),
                    "\\$\\{MONITORING:(.+?)}", matchResult -> {
                        String key = matchResult.group(1);
                        String value = attributes.get(key);
                        if (value == null) {
                            throw new IllegalArgumentException("No attribute found for key " + key);
                        }
                        log.info("Using {}: {}", key, value);
                        return value;
                    });
            RuleChainMetaData metaData = JacksonUtil.fromString(metadataJson, RuleChainMetaData.class);
            metaData.setRuleChainId(ruleChainId);
            scClient.saveRuleChainMetaData(metaData);
            scClient.saveEntityAttributesV2(ruleChainId, DataConstants.SERVER_SCOPE, JacksonUtil.newObjectNode()
                    .put("version", newVersion));
        }

        Asset asset = getOrCreateMonitoringAsset();
        Dashboard dashboard = getOrCreateMonitoringDashboard();
        this.dashboardId = Optional.ofNullable(dashboard).map(Dashboard::getId).orElse(null);

        // Public access is granted through public entity groups
        EntityGroupInfo publicAssetsGroup = getOrCreatePublicGroup(ENTITY_GROUP_PUBLIC_ASSETS_NAME, EntityType.ASSET);
        addEntityToGroupIfMissing(publicAssetsGroup, asset.getId());

        EntityGroupInfo publicDashboardsGroup = getOrCreatePublicGroup(ENTITY_GROUP_PUBLIC_DASHBOARDS_NAME, EntityType.DASHBOARD);
        addEntityToGroupIfMissing(publicDashboardsGroup, dashboard.getId());

    }

    public Asset getOrCreateMonitoringAsset() {
        String assetName = "[Monitoring] Latencies";
        return scClient.findAsset(assetName).orElseGet(() -> {
            Asset asset = new Asset();
            asset.setType("Monitoring");
            asset.setName(assetName);
            asset = scClient.saveAsset(asset);
            log.info("Created monitoring asset {}", asset.getId());
            return asset;
        });
    }

    public void checkEntities(TransportMonitoringConfig config, TransportMonitoringTarget target) {
        Device device = getOrCreateDevice(config, target);
        DeviceCredentials credentials = scClient.getDeviceCredentialsByDeviceId(device.getId())
                .orElseThrow(() -> new IllegalArgumentException("No credentials found for device " + device.getId()));

        DeviceConfig deviceConfig = new DeviceConfig();
        deviceConfig.setId(device.getId().toString());
        deviceConfig.setName(device.getName());
        deviceConfig.setCredentials(credentials);
        target.setDevice(deviceConfig);
    }

    private Device getOrCreateDevice(TransportMonitoringConfig config, TransportMonitoringTarget target) {
        TransportType transportType = config.getTransportType();
        String deviceName = String.format("%s %s (%s) - %s", target.getNamePrefix(), transportType.getName(), target.getQueue(), target.getBaseUrl()).trim();
        Device device = scClient.getTenantDevice(deviceName).orElse(null);
        if (device != null) {
            if (calculatedFieldsMonitoringEnabled) {
                CalculatedField calculatedField = scClient.getCalculatedFieldsByEntityId(device.getId(), new PageLink(1, 0, TEST_CF_TELEMETRY_KEY))
                        .getData().stream().findFirst().orElse(null);
                if (calculatedField == null) {
                    createCalculatedField(device);
                }
            }
            return device;
        }

        log.info("Creating new device '{}'", deviceName);
        device = new Device();
        device.setName(deviceName);

        DeviceCredentials credentials = new DeviceCredentials();
        credentials.setCredentialsId(RandomStringUtils.secure().nextAlphabetic(20));
        DeviceData deviceData = new DeviceData();
        deviceData.setConfiguration(new DefaultDeviceConfiguration());

        DeviceProfile deviceProfile = getOrCreateDeviceProfile(config, target);
        device.setType(deviceProfile.getName());
        device.setDeviceProfileId(deviceProfile.getId());

        if (transportType != TransportType.LWM2M) {
            deviceData.setTransportConfiguration(new DefaultDeviceTransportConfiguration());
            credentials.setCredentialsType(DeviceCredentialsType.ACCESS_TOKEN);
        } else {
            deviceData.setTransportConfiguration(new Lwm2mDeviceTransportConfiguration());
            credentials.setCredentialsType(DeviceCredentialsType.LWM2M_CREDENTIALS);
            LwM2MDeviceCredentials lwm2mCreds = new LwM2MDeviceCredentials();
            NoSecClientCredential client = new NoSecClientCredential();
            client.setEndpoint(credentials.getCredentialsId());
            lwm2mCreds.setClient(client);
            LwM2MBootstrapClientCredentials bootstrap = new LwM2MBootstrapClientCredentials();
            bootstrap.setBootstrapServer(new NoSecBootstrapClientCredential());
            bootstrap.setLwm2mServer(new NoSecBootstrapClientCredential());
            lwm2mCreds.setBootstrap(bootstrap);
            credentials.setCredentialsValue(JacksonUtil.toString(lwm2mCreds));
        }

        device = scClient.saveDeviceWithCredentials(device, credentials).get();
        if (calculatedFieldsMonitoringEnabled) {
            createCalculatedField(device);
        }
        return device;
    }

    private DeviceProfile getOrCreateDeviceProfile(TransportMonitoringConfig config, TransportMonitoringTarget target) {
        TransportType transportType = config.getTransportType();
        String profileName = String.format("%s %s (%s)", target.getNamePrefix(), transportType.getName(), target.getQueue()).trim();
        DeviceProfile deviceProfile = scClient.getDeviceProfiles(new PageLink(1, 0, profileName)).getData()
                .stream().findFirst().orElse(null);
        if (deviceProfile != null) {
            return deviceProfile;
        }

        log.info("Creating new device profile '{}'", profileName);
        if (transportType != TransportType.LWM2M) {
            deviceProfile = new DeviceProfile();
            deviceProfile.setType(DeviceProfileType.DEFAULT);
            deviceProfile.setTransportType(DeviceTransportType.DEFAULT);
            DeviceProfileData profileData = new DeviceProfileData();
            profileData.setConfiguration(new DefaultDeviceProfileConfiguration());
            profileData.setTransportConfiguration(new DefaultDeviceProfileTransportConfiguration());
            deviceProfile.setProfileData(profileData);
        } else {
            scClient.getResources(new PageLink(1, 0, "LwM2M Monitoring")).getData()
                    .stream().findFirst()
                    .orElseGet(() -> {
                        ScResource newResource = ResourceUtils.getResource("lwm2m/resource.json", ScResource.class);
                        log.info("Creating LwM2M resource");
                        return scClient.saveResource(newResource);
                    });
            deviceProfile = ResourceUtils.getResource("lwm2m/device_profile.json", DeviceProfile.class);
        }

        deviceProfile.setName(profileName);
        deviceProfile.setDefaultQueueName(target.getQueue());
        return scClient.saveDeviceProfile(deviceProfile);
    }

    private void createCalculatedField(Device device) {
        log.info("Creating calculated field for device '{}'", device.getName());
        CalculatedField calculatedField = new CalculatedField();
        calculatedField.setName(TEST_CF_TELEMETRY_KEY);
        calculatedField.setEntityId(device.getId());
        calculatedField.setType(CalculatedFieldType.SCRIPT);
        ScriptCalculatedFieldConfiguration configuration = new ScriptCalculatedFieldConfiguration();
        Argument testDataArgument = new Argument();
        testDataArgument.setRefEntityKey(new ReferencedEntityKey(TEST_TELEMETRY_KEY, ArgumentType.TS_LATEST, null));
        configuration.setArguments(Map.of(
                TEST_TELEMETRY_KEY, testDataArgument
        ));
        configuration.setExpression("return { \"" + TEST_CF_TELEMETRY_KEY + "\": " + TEST_TELEMETRY_KEY + " + \"-cf\" };");
        configuration.setOutput(new TimeSeriesOutput());
        calculatedField.setConfiguration(configuration);
        calculatedField.setDebugMode(true);
        scClient.saveCalculatedField(calculatedField);
    }

    public String getDashboardPublicLink() {
        String link = "";
        try {
            if (dashboardId == null) {
                return link;
            }
            Optional<DashboardInfo> infoOpt = scClient.getDashboardInfoById(dashboardId);
            if (infoOpt.isPresent()) {
                // the public link is based on the public entity group that contains this dashboard
                EntityGroupInfo publicDashboardsGroup = getOrCreatePublicGroup(ENTITY_GROUP_PUBLIC_DASHBOARDS_NAME, EntityType.DASHBOARD);
                JsonNode additionalInfo = publicDashboardsGroup.getAdditionalInfo();
                String publicCustomerId = null;
                if (additionalInfo != null && additionalInfo.has("publicCustomerId")) {
                    publicCustomerId = additionalInfo.get("publicCustomerId").asText();
                }
                if (publicCustomerId != null && !publicCustomerId.isEmpty()) {
                    link = buildPublicDashboardLink(dashboardId, publicCustomerId);
                    log.info("Public Monitoring dashboard link: {}", link);
                } else {
                    log.warn("Public dashboards group doesn't contain publicCustomerId. Public link can't be generated.");
                }
            }
        } catch (Exception e) {
            log.error("Failed to get a public link to Monitoring dashboard ", e);
        }
        return link;
    }

    private Dashboard getOrCreateMonitoringDashboard() {
        Dashboard existing = findDashboardByTitle(DASHBOARD_TITLE).orElse(null);
        if (existing != null) {
            log.debug("Found Monitoring dashboard '{}' with id {}", existing.getTitle(), existing.getId());
            return existing;
        }

        Dashboard dashboardFromResource = ResourceUtils.getResource(DASHBOARD_RESOURCE_PATH, Dashboard.class);
        dashboardFromResource.setTitle(DASHBOARD_TITLE);
        //Optional.ofNullable(existing).map(Dashboard::getId).ifPresent(dashboardFromResource::setId);
        Dashboard saved = scClient.saveDashboard(dashboardFromResource);
        log.info("Created Monitoring dashboard '{}' with id {}", saved.getTitle(), saved.getId());
        return saved;
    }

    private Optional<Dashboard> findDashboardByTitle(String title) {
        // Use text search first and then filter by exact title
        PageData<DashboardInfo> page = scClient.getTenantDashboards(new PageLink(10, 0, title));
        return page.getData().stream()
                .filter(info -> title.equals(info.getTitle()))
                .findFirst()
                .flatMap(info -> scClient.getDashboardById(info.getId()));
    }

    private String buildPublicDashboardLink(DashboardId dashboardId, String publicCustomerId) {
        String base = getBaseUrl();
        return String.format("%s/dashboard/%s?publicId=%s", base, dashboardId.getId().toString(), publicCustomerId);
    }

    private EntityGroupInfo getOrCreatePublicGroup(String groupName, EntityType type) {
        // Owner is the current tenant
        EntityId ownerId = scClient.getUser().map(User::getOwnerId).orElseThrow();
        // Try to find existing group by owner and name
        EntityGroupInfo group = scClient.getEntityGroupInfoByOwnerAndNameAndType(ownerId, type, groupName)
                .orElse(null);
        if (group == null) {
            EntityGroup newGroup = new EntityGroup();
            newGroup.setName(groupName);
            newGroup.setType(type);
            newGroup.setOwnerId(ownerId);
            EntityGroupInfo saved = scClient.saveEntityGroup(newGroup);
            // Make group public (idempotent)
            try {
                scClient.makeEntityGroupPublic(saved.getId());
            } catch (HttpClientErrorException e) {
                if (!(e.getStatusCode() == HttpStatus.BAD_REQUEST &&
                        e.getResponseBodyAsString() != null &&
                        e.getResponseBodyAsString().contains("already public"))) {
                    throw e;
                }
            }
            // Refetch to ensure updated additionalInfo (isPublic, publicCustomerId)
            return scClient.getEntityGroupById(saved.getId()).orElse(saved);
        } else {
            if (!group.isPublic()) {
                try {
                    scClient.makeEntityGroupPublic(group.getId());
                } catch (HttpClientErrorException e) {
                    if (!(e.getStatusCode() == HttpStatus.BAD_REQUEST &&
                            e.getResponseBodyAsString() != null &&
                            e.getResponseBodyAsString().contains("already public"))) {
                        throw e;
                    }
                }
                group = scClient.getEntityGroupById(group.getId()).orElse(group);
            }
            return group;
        }
    }

    private void addEntityToGroupIfMissing(EntityGroupInfo group, EntityId entityId) {
        boolean present = false;
        try {
            // Check presence using REST call
            present = scClient.getGroupEntity(group.getId(), entityId).isPresent();
        } catch (HttpClientErrorException e) {
            String body = e.getResponseBodyAsString();
            if (e.getStatusCode() == HttpStatus.BAD_REQUEST && body != null && body.contains("not present in entity group")) {
                // Treat as not present; we'll add it below
                present = false;
            } else {
                throw e;
            }
        }
        if (!present) {
            scClient.addEntitiesToEntityGroup(group.getId(), List.of(entityId));
        }
    }

    private String getBaseUrl() {
        // ScClient.baseURL contains the root url, without trailing slash
        try {
            var baseUrlField = scClient.getClass().getSuperclass().getDeclaredField("baseURL");
            baseUrlField.setAccessible(true);
            return (String) baseUrlField.get(scClient);
        } catch (Exception e) {
            log.warn("Unable to access baseURL from RestClient. Falling back to http://localhost:8080");
            return "http://localhost:8080";
        }
    }

    public void checkEntities(IntegrationMonitoringConfig config, IntegrationMonitoringTarget target) {
        Device device = getOrCreateDevice(config, target);
        DeviceConfig deviceConfig = new DeviceConfig();
        deviceConfig.setId(device.getId().toString());
        deviceConfig.setName(device.getName());
        target.setDevice(deviceConfig);

        Converter converter = getOrCreateConverter();
        Integration integration = getOrCreateIntegration(config, target, converter.getId());
        target.setIntegration(integration);
    }

    private Device getOrCreateDevice(IntegrationMonitoringConfig config, IntegrationMonitoringTarget target) {
        String deviceName = String.format("%s %s integration - %s", target.getNamePrefix(), config.getIntegrationType().getName(), target.getBaseUrl()).trim();
        return scClient.getTenantDevice(deviceName)
                .orElseGet(() -> {
                    Device defaultDevice = ResourceUtils.getResource("integration/device.json", Device.class);
                    defaultDevice.setName(deviceName);
                    log.info("Creating new device '{}'", deviceName);
                    return scClient.saveDevice(defaultDevice);
                });
    }

    private Integration getOrCreateIntegration(IntegrationMonitoringConfig config, IntegrationMonitoringTarget target, ConverterId converterId) {
        String integrationName = String.format("%s %s integration", target.getNamePrefix(), config.getIntegrationType().getName()).trim();
        return scClient.getIntegrations(new PageLink(1, 0, integrationName)).getData()
                .stream().findFirst()
                .orElseGet(() -> {
                    Integration defaultIntegration = ResourceUtils.getResource("integration/" + config.getIntegrationType().name().toLowerCase() + "/integration.json", Integration.class);
                    defaultIntegration.setName(integrationName);
                    defaultIntegration.setDefaultConverterId(converterId);
                    defaultIntegration.setRoutingKey(UUID.randomUUID().toString());
                    List<String> configParams;
                    switch (config.getIntegrationType()) {
                        case MQTT -> {
                            URI url = URI.create(target.getBaseUrl());
                            configParams = List.of(
                                    url.getHost() /* %1$s */,
                                    String.valueOf(url.getPort()) /* %2$s */,
                                    defaultIntegration.getRoutingKey() /* %3$s */,
                                    RandomStringUtils.randomNumeric(6) /* client id suffix, %4$s */
                            );
                        }
                        default -> {
                            configParams = List.of(
                                    target.getBaseUrl() /* %1$s */,
                                    defaultIntegration.getRoutingKey() /* %2$s */
                            );
                        }
                    }
                    defaultIntegration.setConfiguration(JacksonUtil.toJsonNode(
                            String.format(defaultIntegration.getConfiguration().toString(),
                                    configParams.toArray())));
                    log.info("Creating new integration '{}'", integrationName);
                    return scClient.saveIntegration(defaultIntegration);
                });
    }

    private Converter getOrCreateConverter() {
        String converterName = "Default converter";
        return scClient.getConverters(new PageLink(1, 0, converterName)).getData()
                .stream().findFirst()
                .orElseGet(() -> {
                    Converter defaultConverter = ResourceUtils.getResource("integration/converter.json", Converter.class);
                    defaultConverter.setName(converterName);
                    log.info("Creating new converter '{}'", converterName);
                    return scClient.saveConverter(defaultConverter);
                });
    }

}
