// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.scheduler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.OtaPackageInfo;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.OtaPackageId;
import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.ReportJobConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.report.ReportConfig;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.common.data.scheduler.SchedulerEventInfo;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.dao.device.DeviceProfileService;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.ota.OtaPackageService;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.service.partition.AbstractPartitionBasedService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

import static java.util.Collections.emptyList;
import static com.sconnect.server.common.data.DataConstants.EXPIRATION_TIME;
import static com.sconnect.server.common.data.DataConstants.GENERATE_DASHBOARD_REPORT;
import static com.sconnect.server.common.data.DataConstants.GENERATE_REPORT;
import static com.sconnect.server.common.data.DataConstants.TIMEOUT;
import static com.sconnect.server.common.data.DataConstants.UPDATE_FIRMWARE;
import static com.sconnect.server.common.data.DataConstants.UPDATE_SOFTWARE;
import static com.sconnect.server.dao.scheduler.BaseSchedulerEventService.getOriginatorId;

@ScCoreComponent
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultSchedulerService extends AbstractPartitionBasedService<TenantId> implements SchedulerService {

    private final TenantService tenantService;
    private final ScClusterService clusterService;
    private final PartitionService partitionService;
    private final SchedulerEventService schedulerEventService;
    private final OtaPackageStateService firmwareStateService;
    private final DeviceService deviceService;
    private final DeviceProfileService deviceProfileService;
    private final EntityGroupService entityGroupService;
    private final DeviceGroupOtaPackageService deviceGroupOtaPackageService;
    private final OtaPackageService otaPackageService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final JobManager jobManager;

    @Value("${server.rest.server_side_rpc.min_timeout:5000}")
    protected long minTimeout;

    private final ConcurrentMap<TenantId, List<SchedulerEventId>> tenantEvents = new ConcurrentHashMap<>();
    private final ConcurrentMap<SchedulerEventId, SchedulerEventMetaData> eventsMetaData = new ConcurrentHashMap<>();

    volatile boolean firstRun = true;

    private String serviceId;

    @PostConstruct
    public void init() {
        super.init();
        serviceId = serviceInfoProvider.getServiceId();
    }

    @PreDestroy
    public void stop() {
        super.stop();
    }

    @Override
    protected String getServiceName() {
        return "Scheduler";
    }

    @Override
    protected String getSchedulerExecutorName() {
        return "scheduler-service";
    }

    @Override
    public void onSchedulerEventAdded(SchedulerEventInfo event) {
        sendSchedulerEvent(event.getTenantId(), event.getId(), true, false, false);
    }

    @Override
    public void onSchedulerEventUpdated(SchedulerEventInfo event) {
        sendSchedulerEvent(event.getTenantId(), event.getId(), false, true, false);
    }

    @Override
    public void onSchedulerEventDeleted(SchedulerEventInfo event) {
        sendSchedulerEvent(event.getTenantId(), event.getId(), false, false, true);
    }

    @Override
    public void onQueueMsg(TransportProtos.SchedulerServiceMsgProto proto, ScCallback callback) {
        log.debug("onQueueMsg proto {}", proto);
        TenantId tenantId = TenantId.fromUUID(new UUID(proto.getTenantIdMSB(), proto.getTenantIdLSB()));
        SchedulerEventId eventId = new SchedulerEventId(new UUID(proto.getEventIdMSB(), proto.getEventIdLSB()));
        if (proto.getDeleted()) {
            onEventDeleted(eventId);
        } else {
            SchedulerEventInfo event = schedulerEventService.findSchedulerEventInfoById(tenantId, eventId);
            if (event != null) {
                if (proto.getAdded() && !eventsMetaData.containsKey(event.getId())) {
                    scheduleAndAddToMap(event);
                } else {
                    SchedulerEventMetaData oldMd = eventsMetaData.remove(event.getId());
                    if (oldMd != null && oldMd.getNextTaskFuture() != null) {
                        oldMd.getNextTaskFuture().cancel(false);
                    }
                    scheduleAndAddToMap(event);
                }
            }
        }
        callback.onSuccess();
    }

    @Override
    protected Map<TopicPartitionInfo, List<ListenableFuture<?>>> onAddedPartitions(Set<TopicPartitionInfo> addedPartitions) {
        log.info("Scheduler service {}", firstRun ? "Initializing" : "Updating");
        long ts = System.currentTimeMillis();
        PageDataIterable<Tenant> tenantIterator = new PageDataIterable<>(tenantService::findTenants, 1024);
        for (Tenant tenant : tenantIterator) {
            TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenant.getId(), tenant.getId());
            if (addedPartitions.contains(tpi)) {
                addToPartitionedTenants(tenant, tpi);
                addEventsForTenant(ts, tenant);
            }
        }
        log.info("Scheduler service {}.", firstRun ? "initialized" : "updated");
        firstRun = false;
        return Collections.emptyMap();
    }

    @Override
    protected void cleanupEntityOnPartitionRemoval(TenantId entityId) {
        removeEvents(entityId);
    }

    void removeEvents(TenantId tenantId) {
        tenantEvents.getOrDefault(tenantId, emptyList()).forEach(this::onEventDeleted);
        tenantEvents.remove(tenantId);
    }

    void addToPartitionedTenants(Tenant tenant, TopicPartitionInfo tpi) {
        partitionedEntities.computeIfAbsent(tpi, key -> ConcurrentHashMap.newKeySet()).add(tenant.getId());
    }

    private void addEventsForTenant(long ts, Tenant tenant) {
        log.debug("[{}] Fetching scheduled events for tenant.", tenant.getId());
        List<SchedulerEventId> eventIds = new ArrayList<>();
        List<SchedulerEventInfo> events = schedulerEventService.findSchedulerEventsByTenantIdAndEnabled(tenant.getId(), true);
        long scheduled = 0L;
        long passedAway = 0L;
        for (SchedulerEventInfo event : events) {
            SchedulerEventMetaData md = getSchedulerEventMetaData(event);
            if (!md.getDescriptor().passedAway(ts)) {
                eventsMetaData.put(event.getId(), md);
                eventIds.add(event.getId());
                scheduled++;
            } else {
                passedAway++;
            }

            scheduleNextEvent(ts, event, md);
        }
        tenantEvents.put(tenant.getId(), eventIds);
        log.debug("[{}] Fetched scheduled events for tenant. Scheduling {} events. Found {} passed events.", tenant.getId(), scheduled, passedAway);
    }

    private void scheduleNextEvent(long ts, SchedulerEventInfo event, SchedulerEventMetaData md) {
        if (!event.isEnabled()) {
            return;
        }
        long eventTs = md.getDescriptor().getNextEventTime(ts);
        if (eventTs != 0L) {
            log.debug("schedule next event for ts {}, event {}, metadata {}", ts, event, md);
            long eventDelay = eventTs - ts;
            md.setNextTaskFuture(scheduledExecutor.schedule(() -> processEvent(event.getTenantId(), event.getId()), eventDelay, TimeUnit.MILLISECONDS));
        }
    }

    private SchedulerEventMetaData getSchedulerEventMetaData(SchedulerEventInfo event) {
        return new SchedulerEventMetaData(event.toDescriptor());
    }

    private void processEvent(TenantId tenantId, SchedulerEventId eventId) {
        log.debug("processEvent tenant {}, event {}", tenantId, eventId);
        SchedulerEventMetaData md = eventsMetaData.get(eventId);
        if (md != null) {
            try {
                SchedulerEvent event = schedulerEventService.findSchedulerEventById(tenantId, eventId);
                if (event != null) {
                    try {
                        JsonNode configuration = event.getConfiguration();
                        String msgType = getMsgType(event, configuration);
                        EntityId originatorId = getOriginatorId(event);

                        boolean isFirmwareUpdate = UPDATE_FIRMWARE.equals(event.getType());
                        boolean isSoftwareUpdate = UPDATE_SOFTWARE.equals(event.getType());

                        if (isFirmwareUpdate || isSoftwareUpdate) {
                            OtaPackageId firmwareId = JacksonUtil.convertValue(configuration.get("msgBody"), OtaPackageId.class);

                            OtaPackageInfo firmwareInfo = otaPackageService.findOtaPackageInfoById(tenantId, firmwareId);

                            if (firmwareInfo == null) {
                                throw new RuntimeException("Failed to process event: OtaPackage with id [" + firmwareId + "] not found!");
                            }

                            switch (originatorId.getEntityType()) {
                                case DEVICE:
                                    Device device = deviceService.findDeviceById(tenantId, (DeviceId) originatorId);
                                    if (device == null) {
                                        throw new RuntimeException("Failed to process event: Device with id [" + originatorId + "] not found!");
                                    }
                                    if (isFirmwareUpdate) {
                                        device.setFirmwareId(firmwareId);
                                    } else {
                                        device.setSoftwareId(firmwareId);
                                    }
                                    deviceService.saveDevice(device);
                                    break;
                                case ENTITY_GROUP:
                                    EntityGroup deviceGroup = entityGroupService.findEntityGroupById(tenantId, (EntityGroupId) originatorId);
                                    if (deviceGroup == null) {
                                        throw new RuntimeException("Failed to process event: Device group with id [" + originatorId + "] not found!");
                                    }
                                    DeviceGroupOtaPackage oldDgf = deviceGroupOtaPackageService.findDeviceGroupOtaPackageByGroupIdAndType(deviceGroup.getId(), firmwareInfo.getType());
                                    DeviceGroupOtaPackage dgop = new DeviceGroupOtaPackage();
                                    dgop.setOtaPackageType(firmwareInfo.getType());
                                    dgop.setGroupId(deviceGroup.getId());
                                    dgop.setOtaPackageId(firmwareId);
                                    if (oldDgf != null) {
                                        dgop.setId(oldDgf.getId());
                                    }
                                    firmwareStateService.update(tenantId, deviceGroupOtaPackageService.saveDeviceGroupOtaPackage(tenantId, dgop), oldDgf);
                                    break;
                                case DEVICE_PROFILE:
                                    DeviceProfile deviceProfile = deviceProfileService.findDeviceProfileById(tenantId, (DeviceProfileId) originatorId);
                                    if (deviceProfile == null) {
                                        throw new RuntimeException("Failed to process event: Device profile with id [" + originatorId + "] not found!");
                                    }
                                    if (isFirmwareUpdate) {
                                        deviceProfile.setFirmwareId(firmwareId);
                                    } else {
                                        deviceProfile.setSoftwareId(firmwareId);
                                    }
                                    firmwareStateService.update(deviceProfileService.saveDeviceProfile(deviceProfile), isFirmwareUpdate, isSoftwareUpdate);
                                    break;
                                default:
                                    throw new RuntimeException("Not implemented!");
                            }
                        }
                        if (GENERATE_REPORT.equals(event.getType())) {
                            ReportConfig reportConfig = JacksonUtil.treeToValue(configuration, ReportConfig.class);
                            Job job = Job.newReportJob()
                                    .tenantId(tenantId)
                                    .customerId(event.getCustomerId())
                                    .reportTemplateId(reportConfig.getReportTemplateId())
                                    .userId(reportConfig.getUserId())
                                    .timezone(reportConfig.getTimezone())
                                    .makePublic(reportConfig.isMakePublic())
                                    .targets(reportConfig.getTargets())
                                    .notificationTemplateId(reportConfig.getNotificationTemplateId())
                                    .build();
                            ReportJobConfiguration jobConfig = job.getConfiguration();
                            jobConfig.setSchedulerEventInfo(new EntityInfo(eventId, event.getName()));
                            jobManager.submitJob(job);
                        } else {
                            ScMsgMetaData scMsgMD = getScMsgMetaData(event, configuration);
                            ScMsg scMsg = ScMsg.newMsg()
                                    .type(msgType)
                                    .originator(originatorId)
                                    .metaData(scMsgMD)
                                    .dataType(ScMsgDataType.JSON)
                                    .data(getMsgBody(event.getConfiguration()))
                                    .build();
                            log.debug("pushing message to the rule engine tenant {}, originator {}, msg {}", tenantId, originatorId, scMsg);
                            clusterService.pushMsgToRuleEngine(tenantId, originatorId, scMsg, null);
                        }
                    } catch (Exception e) {
                        log.error("[{}][{}] Failed to trigger event", event.getTenantId(), eventId, e);
                    }
                    scheduleNextEvent(System.currentTimeMillis(), event, md);
                } else {
                    log.debug("[{}] Triggered event is not present in the database.", eventId);
                    eventsMetaData.remove(eventId);
                }
            } catch (Exception e) {
                log.error("[{}] Failed to findSchedulerEventById. Retrying to re-process this event in a moment", eventId, e);
                md.setNextTaskFuture(scheduledExecutor.schedule(() -> processEvent(tenantId, eventId), 1, TimeUnit.MINUTES));
            }
        } else {
            log.debug("[{}] Triggered processing of removed event.", eventId);
        }
    }

    private String getMsgBody(JsonNode configuration) throws JsonProcessingException {
        return JacksonUtil.toString(configuration.get("msgBody"));
    }

    private String getMsgType(SchedulerEvent event, JsonNode configuration) {
        // Resolved through SchedulerEvent so dispatch cannot drift from the entitlement gates, which read the
        // same rule off the same class. The alias below stays local: it is a rule-node compatibility detail.
        String msgType = SchedulerEvent.resolveMsgType(event.getType(), configuration);
        return msgType.equals(GENERATE_DASHBOARD_REPORT) ? ScMsgType.generateReport.name() : msgType;
    }

    private ScMsgMetaData getScMsgMetaData(SchedulerEvent event, JsonNode configuration) throws JsonProcessingException {
        HashMap<String, String> metaData = new HashMap<>();
        if (configuration.has("metadata") && !configuration.get("metadata").isNull()) {
            for (Entry<String, JsonNode> kv : configuration.get("metadata").properties()) {
                metaData.put(kv.getKey(), kv.getValue().asText());
            }
        } else {
            metaData.put("customerId", event.getCustomerId().getId().toString());
            metaData.put("eventName", event.getName());
            if (event.getAdditionalInfo() != null) {
                metaData.put("additionalInfo", JacksonUtil.toString(event.getAdditionalInfo()));
            }
        }

        if ("sendRpcRequest".equals(event.getType())) {
            metaData.put("originServiceId", serviceId);
            if (metaData.get(TIMEOUT) != null) {
                metaData.put(EXPIRATION_TIME, String.valueOf(System.currentTimeMillis() + Math.max(minTimeout, Long.parseLong(metaData.get(TIMEOUT)))));
            }
        }

        return new ScMsgMetaData(metaData);
    }

    void onEventDeleted(SchedulerEventId eventId) {
        log.debug("onEventDeleted event {}", eventId);
        SchedulerEventMetaData oldMd = eventsMetaData.remove(eventId);
        if (oldMd != null && oldMd.getNextTaskFuture() != null) {
            oldMd.getNextTaskFuture().cancel(false);
        }
    }

    private void scheduleAndAddToMap(SchedulerEventInfo event) {
        log.debug("scheduleAndAddToMap event {}", event);
        long ts = System.currentTimeMillis();
        SchedulerEventMetaData eventMd = getSchedulerEventMetaData(event);
        eventsMetaData.put(event.getId(), eventMd);
        scheduleNextEvent(ts, event, eventMd);
    }

    private void sendSchedulerEvent(TenantId tenantId, SchedulerEventId eventId, boolean added, boolean updated, boolean deleted) {
        log.trace("sendSchedulerEvent tenantId {}, eventId {}, added {}, updated {}, deleted {}", tenantId, eventId, added, updated, deleted);
        TransportProtos.SchedulerServiceMsgProto.Builder builder = TransportProtos.SchedulerServiceMsgProto.newBuilder();
        builder.setTenantIdMSB(tenantId.getId().getMostSignificantBits());
        builder.setTenantIdLSB(tenantId.getId().getLeastSignificantBits());
        builder.setEventIdMSB(eventId.getId().getMostSignificantBits());
        builder.setEventIdLSB(eventId.getId().getLeastSignificantBits());
        builder.setAdded(added);
        builder.setUpdated(updated);
        builder.setDeleted(deleted);
        TransportProtos.SchedulerServiceMsgProto msg = builder.build();
        log.trace("msg {}", msg);
        // Routing by tenant id.
        TransportProtos.ToCoreMsg toCoreMsg = TransportProtos.ToCoreMsg.newBuilder().setSchedulerServiceMsg(msg).build();
        log.trace("toCoreMsg.hasSchedulerServiceMsg() {} toCoreMsg {}", toCoreMsg.hasSchedulerServiceMsg(), toCoreMsg);
        clusterService.pushMsgToCore(tenantId, tenantId, toCoreMsg,
                new ScQueueCallback() {
                    @Override
                    public void onSuccess(ScQueueMsgMetadata metadata) {
                        log.trace("sendSchedulerEvent onSuccess tenantId {}, eventId {}, added {}, updated {}, deleted {}", tenantId, eventId, added, updated, deleted);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        log.trace("sendSchedulerEvent onFailure tenantId {}, eventId {}, added {}, updated {}, deleted {}", tenantId, eventId, added, updated, deleted, t);
                    }
                });
    }

}
