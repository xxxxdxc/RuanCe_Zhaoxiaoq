// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.service;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.context.support.AnnotationConfigContextLoader;
import org.testcontainers.shaded.org.apache.commons.lang3.NotImplementedException;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.DeviceProfileType;
import com.sconnect.server.common.data.DeviceTransportType;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.OtaPackage;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.agent.Agent;
import com.sconnect.server.common.data.agent.AgentAppProfile;
import com.sconnect.server.common.data.agent.AgentApplicationType;
import com.sconnect.server.common.data.agent.AgentProfile;
import com.sconnect.server.common.data.agent.AgentProvisionType;
import com.sconnect.server.common.data.agent.config.AgentAppConfigType;
import com.sconnect.server.common.data.agent.config.DockerComposeConfig;
import com.sconnect.server.common.data.agent.step.ComposeStartStep;
import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.device.profile.DefaultDeviceProfileConfiguration;
import com.sconnect.server.common.data.device.profile.DefaultDeviceProfileTransportConfiguration;
import com.sconnect.server.common.data.device.profile.DeviceProfileData;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.event.RuleNodeDebugEvent;
import com.sconnect.server.common.data.group.ColumnConfiguration;
import com.sconnect.server.common.data.group.ColumnType;
import com.sconnect.server.common.data.group.EntityField;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.group.EntityGroupConfiguration;
import com.sconnect.server.common.data.housekeeper.HousekeeperTaskType;
import com.sconnect.server.common.data.housekeeper.TenantEntitiesDeletionHousekeeperTask;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.RoleId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.TenantProfileId;
import com.sconnect.server.common.data.oauth2.MapperType;
import com.sconnect.server.common.data.oauth2.OAuth2Client;
import com.sconnect.server.common.data.oauth2.OAuth2CustomMapperConfig;
import com.sconnect.server.common.data.oauth2.OAuth2MapperConfig;
import com.sconnect.server.common.data.oauth2.PlatformType;
import com.sconnect.server.common.data.ota.ChecksumAlgorithm;
import com.sconnect.server.common.data.ota.OtaPackageType;
import com.sconnect.server.common.data.permission.GroupPermission;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.role.Role;
import com.sconnect.server.common.data.role.RoleType;
import com.sconnect.server.common.msg.housekeeper.HousekeeperClient;
import com.sconnect.server.dao.agent.AgentAppProfileService;
import com.sconnect.server.dao.agent.AgentProfileService;
import com.sconnect.server.dao.agent.AgentService;
import com.sconnect.server.dao.audit.AuditLogLevelFilter;
import com.sconnect.server.dao.audit.AuditLogLevelMask;
import com.sconnect.server.dao.audit.AuditLogLevelProperties;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.entity.EntityDaoService;
import com.sconnect.server.dao.entity.EntityServiceRegistry;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.dao.role.RoleService;
import com.sconnect.server.dao.sql.agent.AppTemplateRegistry;
import com.sconnect.server.dao.tenant.TenantService;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static org.junit.Assert.assertNotNull;

@ActiveProfiles("test")
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = AbstractServiceTest.class, loader = AnnotationConfigContextLoader.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Configuration
@ComponentScan("com.sconnect.server")
public abstract class AbstractServiceTest {

    public static final TenantId SYSTEM_TENANT_ID = TenantId.SYS_TENANT_ID;
    public static final String TEST_TENANT_NAME = "My tenant " + UUID.randomUUID();

    @Autowired
    protected TenantService tenantService;
    @Autowired
    protected RoleService roleService;
    @Autowired
    protected GroupPermissionService groupPermissionService;

    @Autowired
    protected EntityServiceRegistry entityServiceRegistry;

    @Autowired
    protected AppTemplateRegistry appTemplateRegistry;
    @Autowired
    protected AgentService agentService;
    @Autowired
    protected AgentProfileService agentProfileService;
    @Autowired
    protected AgentAppProfileService agentAppProfileService;

    protected Tenant tenant;
    protected TenantId tenantId;

    private Map<AppTemplateRegistry.Key, RegisteredTemplates> appTemplatesBeforeTest;

    @Before
    public void beforeAbstractService() {
        tenant = createTenant();
        tenantId = tenant.getId();
        appTemplatesBeforeTest = snapshotAppTemplates();
    }

    @After
    public void afterAbstractService() {
        restoreAppTemplates(appTemplatesBeforeTest);
        tenantService.deleteTenants();
    }

    public class IdComparator<D extends HasId> implements Comparator<D> {
        @Override
        public int compare(D o1, D o2) {
            return o1.getId().getId().compareTo(o2.getId().getId());
        }
    }

    protected RuleNodeDebugEvent generateEvent(TenantId tenantId, EntityId entityId) throws IOException {
        return generateEvent(tenantId, entityId, null);
    }

    protected RuleNodeDebugEvent generateEvent(TenantId tenantId, EntityId entityId, String eventType) throws IOException {
        if (tenantId == null) {
            tenantId = TenantId.fromUUID(Uuids.timeBased());
        }
        return RuleNodeDebugEvent.builder()
                .tenantId(tenantId)
                .entityId(entityId.getId())
                .serviceId("server A")
                .eventType(eventType)
                .data(JacksonUtil.toString(readFromResource("TestJsonData.json")))
                .build();
    }

    public JsonNode readFromResource(String resourceName) throws IOException {
        try (InputStream is = this.getClass().getClassLoader().getResourceAsStream(resourceName)) {
            return JacksonUtil.fromBytes(Objects.requireNonNull(is).readAllBytes());
        }
    }

    @Bean
    public AuditLogLevelFilter auditLogLevelFilter() {
        Map<String, String> mask = new HashMap<>();
        for (EntityType entityType : EntityType.values()) {
            mask.put(entityType.name().toLowerCase(), AuditLogLevelMask.RW.name());
        }
        var props = new AuditLogLevelProperties();
        props.setMask(mask);
        return new AuditLogLevelFilter(props);
    }

    @Bean
    public HousekeeperClient housekeeperClient() {
        return task -> {
            if (task.getTaskType() == HousekeeperTaskType.DELETE_TENANT_ENTITIES) {
                EntityDaoService entityService = entityServiceRegistry.getServiceByEntityType(((TenantEntitiesDeletionHousekeeperTask) task).getEntityType());
                entityService.deleteByTenantId(task.getTenantId());
            }
        };
    }

    protected DeviceProfile createDeviceProfile(TenantId tenantId, String name) {
        DeviceProfile deviceProfile = new DeviceProfile();
        deviceProfile.setTenantId(tenantId);
        deviceProfile.setName(name);
        deviceProfile.setType(DeviceProfileType.DEFAULT);
        deviceProfile.setTransportType(DeviceTransportType.DEFAULT);
        deviceProfile.setDescription(name + " Test");
        DeviceProfileData deviceProfileData = new DeviceProfileData();
        DefaultDeviceProfileConfiguration configuration = new DefaultDeviceProfileConfiguration();
        DefaultDeviceProfileTransportConfiguration transportConfiguration = new DefaultDeviceProfileTransportConfiguration();
        deviceProfileData.setConfiguration(configuration);
        deviceProfileData.setTransportConfiguration(transportConfiguration);
        deviceProfile.setProfileData(deviceProfileData);
        deviceProfile.setDefault(false);
        deviceProfile.setDefaultRuleChainId(null);
        return deviceProfile;
    }

    protected AssetProfile createAssetProfile(TenantId tenantId, String name) {
        AssetProfile assetProfile = new AssetProfile();
        assetProfile.setTenantId(tenantId);
        assetProfile.setName(name);
        assetProfile.setDescription(name + " Test");
        assetProfile.setDefault(false);
        assetProfile.setDefaultRuleChainId(null);
        return assetProfile;
    }

    public Tenant createTenant() {
        return createTenant(null);
    }

    public Tenant createTenant(TenantProfileId tenantProfileId) {
        Tenant tenant = new Tenant();
        tenant.setTitle(TEST_TENANT_NAME);
        tenant.setTenantProfileId(tenantProfileId);
        Tenant savedTenant = tenantService.saveTenant(tenant);
        assertNotNull(savedTenant);
        return savedTenant;
    }

    protected Edge constructEdge(TenantId tenantId, String name, String type) {
        Edge edge = new Edge();
        edge.setTenantId(tenantId);
        edge.setName(name);
        edge.setType(type);
        edge.setSecret(StringUtils.randomAlphanumeric(20));
        edge.setRoutingKey(StringUtils.randomAlphanumeric(20));
        edge.setCloudEndpoint("http://localhost:8080");
        return edge;
    }

    protected OtaPackage constructDefaultOtaPackage(TenantId tenantId, DeviceProfileId deviceProfileId) {
        OtaPackage firmware = new OtaPackage();
        firmware.setTenantId(tenantId);
        firmware.setDeviceProfileId(deviceProfileId);
        firmware.setType(OtaPackageType.FIRMWARE);
        firmware.setTitle("My firmware");
        firmware.setVersion("3.3.3");
        firmware.setFileName("filename.txt");
        firmware.setContentType("text/plain");
        firmware.setChecksumAlgorithm(ChecksumAlgorithm.SHA256);
        firmware.setChecksum("4bf5122f344554c53bde2ebb8cd2b7e3d1600ad631c385a5d7cce23c7785459a");
        firmware.setData(ByteBuffer.wrap(new byte[]{1}));
        firmware.setDataSize(1L);
        return firmware;
    }

    protected EntityGroup createDeviceGroup(TenantId tenantId, String name) {
        return createEntityGroup(tenantId, EntityType.DEVICE, name);
    }

    protected EntityGroupService getEntityGroupService() {
        throw new NotImplementedException("getEntityGroupService not implemented");
    }

    protected EntityGroup createEntityGroup(TenantId tenantId, EntityType groupType, String name) {
        EntityGroup testDevicesGroup = new EntityGroup();
        testDevicesGroup.setType(groupType);
        testDevicesGroup.setName(name);
        testDevicesGroup.setOwnerId(tenantId);

        EntityGroupConfiguration entityGroupConfiguration = new EntityGroupConfiguration();

        entityGroupConfiguration.setColumns(Collections.singletonList(
                new ColumnConfiguration(ColumnType.ENTITY_FIELD, EntityField.NAME.name().toLowerCase())
        ));

        ObjectNode jsonConfiguration = JacksonUtil.OBJECT_MAPPER.valueToTree(entityGroupConfiguration);
        jsonConfiguration.putObject("settings");
        jsonConfiguration.putObject("actions");
        testDevicesGroup.setConfiguration(jsonConfiguration);
        EntityGroup savedGroup = getEntityGroupService().saveEntityGroup(tenantId, tenantId, testDevicesGroup);
        Assert.assertNotNull(savedGroup);
        return savedGroup;
    }

    protected Role createGenericRole(TenantId tenantId, CustomerId customerId, String name, Map<Resource, List<Operation>> permissions) {
        return createRole(tenantId, customerId, name, RoleType.GENERIC, permissions);
    }

    protected Role createGroupRole(TenantId tenantId, CustomerId customerId, String name, List<Operation> permissions) {
        return createRole(tenantId, customerId, name, RoleType.GROUP, permissions);
    }

    private Role createRole(TenantId tenantId, CustomerId customerId, String name, RoleType roleType, Object permissions) {
        Role role = new Role();
        role.setTenantId(tenantId);
        role.setCustomerId(customerId);
        role.setName(name);
        role.setType(roleType);
        role.setPermissions(JacksonUtil.valueToTree(permissions));
        return roleService.saveRole(tenantId, role);
    }

    protected GroupPermission createGroupPermission(TenantId tenantId, EntityGroupId userGroupId, RoleId genericRoleId) {
        return createGroupPermission(tenantId, userGroupId, genericRoleId, null, null);
    }

    protected GroupPermission createGroupPermission(TenantId tenantId, EntityGroupId userGroupId, RoleId roleId, EntityGroupId entityGroupId, EntityType entityGroupType) {
        GroupPermission groupPermission = new GroupPermission();
        groupPermission.setTenantId(tenantId);
        groupPermission.setUserGroupId(userGroupId);
        groupPermission.setRoleId(roleId);
        groupPermission.setEntityGroupId(entityGroupId);
        groupPermission.setEntityGroupType(entityGroupType);
        return groupPermissionService.saveGroupPermission(tenantId, groupPermission);
    }

    protected DeviceService getDeviceService() {
        throw new NotImplementedException("getDeviceService not implemented");
    }

    protected Device createDevice(TenantId tenantId, String name, DeviceProfileId deviceProfileId) {
        Device device = new Device();
        device.setTenantId(tenantId);
        device.setName(name);
        device.setDeviceProfileId(deviceProfileId);
        Device savedDevice = getDeviceService().saveDevice(device);
        Assert.assertNotNull(savedDevice);
        return savedDevice;
    }

    /**
     * {@link AppTemplateRegistry} is a singleton shared by the whole test context, and registering a template
     * replaces the whole per-(appType, configType) map, so without this every test would permanently redefine
     * the templates the tests running after it see.
     */
    private Map<AppTemplateRegistry.Key, RegisteredTemplates> snapshotAppTemplates() {
        Map<AppTemplateRegistry.Key, RegisteredTemplates> snapshot = new HashMap<>();
        for (AgentApplicationType appType : AgentApplicationType.values()) {
            for (AgentAppConfigType configType : AgentAppConfigType.values()) {
                Map<String, AgentAppTemplate> byVersion = new HashMap<>();
                appTemplateRegistry.list(appType, configType).forEach(t -> byVersion.put(t.getCurrentVersion(), t));
                snapshot.put(new AppTemplateRegistry.Key(appType, configType),
                        new RegisteredTemplates(byVersion, appTemplateRegistry.latest(appType, configType)));
            }
        }
        return snapshot;
    }

    private void restoreAppTemplates(Map<AppTemplateRegistry.Key, RegisteredTemplates> snapshot) {
        if (snapshot == null) {
            return;
        }
        snapshot.forEach((key, templates) ->
                appTemplateRegistry.replace(key.appType(), key.configType(), templates.byVersion(), templates.latest()));
    }

    /** Registers a template without dropping the versions already registered for its (appType, configType). */
    protected AgentAppTemplate registerAppTemplate(AgentAppTemplate template) {
        return registerAppTemplate(template.getAppType(), template);
    }

    protected AgentAppTemplate registerAppTemplate(AgentApplicationType appType, AgentAppTemplate template) {
        AgentAppConfigType configType = template.getConfigType() != null
                ? template.getConfigType() : AgentAppConfigType.DOCKER_COMPOSE;
        Map<String, AgentAppTemplate> byVersion = new HashMap<>();
        appTemplateRegistry.list(appType, configType).forEach(t -> byVersion.put(t.getCurrentVersion(), t));
        byVersion.put(template.getCurrentVersion(), template);
        appTemplateRegistry.replace(appType, configType, byVersion, template);
        return template;
    }

    protected AgentAppTemplate createAppTemplate(AgentApplicationType appType, String version) {
        return createAppTemplate(appType, version, null);
    }

    protected AgentAppTemplate createAppTemplate(AgentApplicationType appType, String version, String nextVersion) {
        AgentAppTemplate template = new AgentAppTemplate();
        template.setAppType(appType);
        template.setCurrentVersion(version);
        template.setNextVersion(nextVersion);
        ComposeStartStep step = new ComposeStartStep();
        step.setId(UUID.randomUUID());
        step.setTitle("start");
        template.setStartSteps(List.of(step));
        template.setUpgradeSteps(List.of(step));
        template.setRestartSteps(List.of(step));
        return template;
    }

    protected Agent createAgent(TenantId tenantId, String name) {
        Agent agent = new Agent();
        agent.setTenantId(tenantId);
        agent.setName(name);
        agent.setRoutingKey(UUID.randomUUID().toString());
        agent.setSecret(StringUtils.randomAlphanumeric(20));
        return agentService.saveAgent(agent);
    }

    protected AgentProfile createAgentProfile(TenantId tenantId, String name) {
        AgentProfile profile = new AgentProfile();
        profile.setTenantId(tenantId);
        profile.setName(name);
        profile.setProvisionType(AgentProvisionType.DISABLED);
        return agentProfileService.saveProfile(profile);
    }

    /** A saved GENERIC app profile on the type's default template version, with a minimal compose. */
    protected AgentAppProfile createAgentAppProfile(TenantId tenantId, String name) {
        AgentAppTemplate template = registerAppTemplate(
                createAppTemplate(AgentApplicationType.GENERIC, AgentApplicationType.GENERIC.getDefaultVersion()));
        AgentAppProfile profile = new AgentAppProfile();
        profile.setTenantId(tenantId);
        profile.setName(name);
        profile.setAppType(AgentApplicationType.GENERIC);
        profile.setTemplateVersion(template.getCurrentVersion());
        DockerComposeConfig config = new DockerComposeConfig();
        config.setCompose(JacksonUtil.newObjectNode().put("version", "3"));
        profile.setConfig(config);
        return agentAppProfileService.saveProfile(profile);
    }

    private record RegisteredTemplates(Map<String, AgentAppTemplate> byVersion, AgentAppTemplate latest) {
    }

    protected OAuth2Client validClientInfo(TenantId tenantId, String title) {
        return validClientInfo(tenantId, title, null);
    }

    protected OAuth2Client validClientInfo(TenantId tenantId, String title, List<PlatformType> platforms) {
        OAuth2Client oAuth2Client = new OAuth2Client();
        oAuth2Client.setTenantId(tenantId);
        oAuth2Client.setCustomerId(new CustomerId(EntityId.NULL_UUID));
        oAuth2Client.setTitle(title);
        oAuth2Client.setClientId(UUID.randomUUID().toString());
        oAuth2Client.setClientSecret(UUID.randomUUID().toString());
        oAuth2Client.setAuthorizationUri(UUID.randomUUID().toString());
        oAuth2Client.setAccessTokenUri(UUID.randomUUID().toString());
        oAuth2Client.setScope(Arrays.asList(UUID.randomUUID().toString(), UUID.randomUUID().toString()));
        oAuth2Client.setPlatforms(platforms == null ? Collections.emptyList() : platforms);
        oAuth2Client.setUserInfoUri(UUID.randomUUID().toString());
        oAuth2Client.setUserNameAttributeName(UUID.randomUUID().toString());
        oAuth2Client.setJwkSetUri(UUID.randomUUID().toString());
        oAuth2Client.setClientAuthenticationMethod(UUID.randomUUID().toString());
        oAuth2Client.setLoginButtonLabel(UUID.randomUUID().toString());
        oAuth2Client.setLoginButtonIcon(UUID.randomUUID().toString());
        oAuth2Client.setAdditionalInfo(JacksonUtil.newObjectNode().put(UUID.randomUUID().toString(), UUID.randomUUID().toString()));
        oAuth2Client.setMapperConfig(
                OAuth2MapperConfig.builder()
                        .allowUserCreation(true)
                        .activateUser(true)
                        .type(MapperType.CUSTOM)
                        .custom(
                                OAuth2CustomMapperConfig.builder()
                                        .url(UUID.randomUUID().toString())
                                        .build()
                        )
                        .build());
        return oAuth2Client;
    }

}
