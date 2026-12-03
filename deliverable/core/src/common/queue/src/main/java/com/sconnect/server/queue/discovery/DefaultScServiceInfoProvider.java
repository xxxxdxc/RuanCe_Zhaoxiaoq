// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.discovery;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.ScTransportService;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ServiceInfo;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.task.TaskProcessor;
import com.sconnect.server.queue.util.AfterContextReady;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.sconnect.common.util.SystemUtil.getCpuCount;
import static com.sconnect.common.util.SystemUtil.getCpuUsage;
import static com.sconnect.common.util.SystemUtil.getDiscSpaceUsage;
import static com.sconnect.common.util.SystemUtil.getMemoryUsage;
import static com.sconnect.common.util.SystemUtil.getTotalDiscSpace;
import static com.sconnect.common.util.SystemUtil.getTotalMemory;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@Slf4j
public class DefaultScServiceInfoProvider implements ScServiceInfoProvider {

    private static final String INTEGRATIONS_NONE = "NONE";
    private static final String INTEGRATIONS_ALL = "ALL";
    @Getter
    @Value("${service.id:#{null}}")
    private String serviceId;

    @Getter
    @Value("${service.type:monolith}")
    private String serviceType;

    @Value("${service.integrations.supported:ALL}")
    private String supportedIntegrationsStr;

    @Value("${service.integrations.excluded:NONE}")
    private String excludedIntegrationsStr;

    @Getter
    @Value("${service.rule_engine.assigned_tenant_profiles:}")
    private Set<UUID> assignedTenantProfiles;

    @Autowired(required = false)
    private EdgeQueryConfig edgeQueryConfig;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired(required = false)
    private List<TaskProcessor<?, ?>> availableTaskProcessors;

    private List<ServiceType> serviceTypes;
    private List<JobType> taskTypes;
    private ServiceInfo serviceInfo;

    private boolean ready = true;

    @PostConstruct
    public void init() {
        if (StringUtils.isEmpty(serviceId)) {
            try {
                serviceId = InetAddress.getLocalHost().getHostName();
            } catch (UnknownHostException e) {
                serviceId = StringUtils.randomAlphabetic(10);
            }
        }
        log.info("Current Service ID: {}", serviceId);
        serviceTypes = isMonolith() ?
                List.of(ServiceType.values()) :
                Collections.singletonList(ServiceType.of(serviceType));
        if (!serviceTypes.contains(ServiceType.SC_RULE_ENGINE) || assignedTenantProfiles == null) {
            assignedTenantProfiles = Collections.emptySet();
        }
        if (serviceTypes.contains(ServiceType.EDGEQUERY)) {
            ready = false;
            if (StringUtils.isBlank(edgeQueryConfig.getLabel())) {
                edgeQueryConfig.setLabel(serviceId);
            }
        }
        if (CollectionsUtil.isNotEmpty(availableTaskProcessors)) {
            taskTypes = availableTaskProcessors.stream()
                    .map(TaskProcessor::getJobType)
                    .toList();
        } else {
            taskTypes = Collections.emptyList();
        }

        generateNewServiceInfoWithCurrentSystemInfo();
    }

    @Override
    public List<IntegrationType> getSupportedIntegrationTypes() {
        List<IntegrationType> supportedIntegrationTypes;
        if (serviceTypes.contains(ServiceType.SC_INTEGRATION_EXECUTOR)) {
            if (StringUtils.isEmpty(supportedIntegrationsStr) || supportedIntegrationsStr.equalsIgnoreCase(INTEGRATIONS_NONE)) {
                supportedIntegrationTypes = Collections.emptyList();
            } else if (supportedIntegrationsStr.equalsIgnoreCase(INTEGRATIONS_ALL)) {
                supportedIntegrationTypes = Arrays.asList(IntegrationType.values());
            } else {
                try {
                    supportedIntegrationTypes = Arrays.stream(supportedIntegrationsStr.split(",")).map(String::trim).map(IntegrationType::valueOf).collect(Collectors.toList());
                } catch (RuntimeException e) {
                    log.warn("Failed to parse supplied integration types: {}", supportedIntegrationsStr);
                    throw e;
                }
            }

            List<IntegrationType> excludedIntegrationTypes;
            if (StringUtils.isEmpty(excludedIntegrationsStr) || excludedIntegrationsStr.equalsIgnoreCase(INTEGRATIONS_NONE)) {
                excludedIntegrationTypes = Collections.emptyList();
            } else if (excludedIntegrationsStr.equalsIgnoreCase(INTEGRATIONS_ALL)) {
                excludedIntegrationTypes = Arrays.asList(IntegrationType.values());
            } else {
                try {
                    excludedIntegrationTypes = Arrays.stream(excludedIntegrationsStr.split(",")).map(String::trim).map(IntegrationType::valueOf).collect(Collectors.toList());
                } catch (RuntimeException e) {
                    log.warn("Failed to parse excluded integration types: {}", excludedIntegrationsStr);
                    throw e;
                }
            }

            supportedIntegrationTypes = supportedIntegrationTypes.stream().filter(it -> !it.isRemoteOnly()).filter(it -> !excludedIntegrationTypes.contains(it)).collect(Collectors.toList());
        } else {
            supportedIntegrationTypes = Collections.emptyList();
        }
        return supportedIntegrationTypes;
    }

    @AfterContextReady
    public void setTransports() {
        serviceInfo = ServiceInfo.newBuilder(serviceInfo)
                .addAllTransports(getTransportServices().stream()
                        .map(ScTransportService::getName)
                        .collect(Collectors.toSet()))
                .build();
    }

    private Collection<ScTransportService> getTransportServices() {
        return applicationContext.getBeansOfType(ScTransportService.class).values();
    }

    @Override
    public ServiceInfo getServiceInfo() {
        return serviceInfo;
    }

    @Override
    public boolean isMonolith() {
        return serviceType.equalsIgnoreCase(ScServiceTypes.MONOLITH);
    }

    @Override
    public boolean isService(ServiceType serviceType) {
        return serviceTypes.contains(serviceType);
    }

    @Override
    public ServiceInfo generateNewServiceInfoWithCurrentSystemInfo() {
        ServiceInfo.Builder builder = ServiceInfo.newBuilder()
                .setServiceId(serviceId)
                .addAllServiceTypes(serviceTypes.stream().map(ServiceType::name).collect(Collectors.toList()))
                .setSystemInfo(getCurrentSystemInfoProto());
        List<IntegrationType> supportedIntegrationTypes = getSupportedIntegrationTypes();
        supportedIntegrationTypes.forEach(integrationType -> builder.addIntegrationTypes(integrationType.name()));

        if (CollectionsUtil.isNotEmpty(assignedTenantProfiles)) {
            builder.addAllAssignedTenantProfiles(assignedTenantProfiles.stream().map(UUID::toString).collect(Collectors.toList()));
        }
        if (edgeQueryConfig != null) {
            builder.setLabel(edgeQueryConfig.getLabel());
        }
        builder.setReady(ready);
        builder.addAllTaskTypes(taskTypes.stream().map(JobType::name).toList());
        return serviceInfo = builder.build();
    }

    @Override
    public boolean setReady(boolean ready) {
        boolean changed = this.ready != ready;
        this.ready = ready;
        return changed;
    }

    private TransportProtos.SystemInfoProto getCurrentSystemInfoProto() {
        TransportProtos.SystemInfoProto.Builder builder = TransportProtos.SystemInfoProto.newBuilder();

        getCpuUsage().ifPresent(builder::setCpuUsage);
        getMemoryUsage().ifPresent(builder::setMemoryUsage);
        getDiscSpaceUsage().ifPresent(builder::setDiskUsage);

        getCpuCount().ifPresent(builder::setCpuCount);
        getTotalMemory().ifPresent(builder::setTotalMemory);
        getTotalDiscSpace().ifPresent(builder::setTotalDiscSpace);

        return builder.build();
    }

}
