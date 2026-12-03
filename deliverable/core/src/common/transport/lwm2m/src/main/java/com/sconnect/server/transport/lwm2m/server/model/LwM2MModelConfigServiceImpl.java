// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.model;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.device.profile.lwm2m.ObjectAttributes;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScLwM2mTransportComponent;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClientContext;
import com.sconnect.server.transport.lwm2m.server.downlink.DownlinkRequestCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.LwM2mDownlinkMsgHandler;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MCancelAllObserveCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MCancelAllRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MCancelObserveCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MCancelObserveRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MObserveCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MObserveRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MReadCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MReadRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MWriteAttributesCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MWriteAttributesRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.composite.ScLwM2MCancelObserveCompositeCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.composite.ScLwM2MCancelObserveCompositeRequest;
import com.sconnect.server.transport.lwm2m.server.downlink.composite.ScLwM2MObserveCompositeCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.composite.ScLwM2MObserveCompositeRequest;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;
import com.sconnect.server.transport.lwm2m.server.store.ScLwM2MModelConfigStore;
import com.sconnect.server.transport.lwm2m.server.uplink.LwM2mUplinkMsgHandler;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import static com.sconnect.server.common.data.device.profile.lwm2m.TelemetryObserveStrategy.COMPOSITE_BY_OBJECT;
import static com.sconnect.server.common.data.device.profile.lwm2m.TelemetryObserveStrategy.SINGLE;
import static com.sconnect.server.transport.lwm2m.utils.LwM2MTransportUtil.deepCopyConcurrentMap;

@Slf4j
@Service
@ScLwM2mTransportComponent
public class LwM2MModelConfigServiceImpl implements LwM2MModelConfigService {

    @Autowired
    ScLwM2MModelConfigStore modelStore;

    @Autowired
    @Lazy
    private LwM2mDownlinkMsgHandler downlinkMsgHandler;
    @Autowired
    @Lazy
    private LwM2mUplinkMsgHandler uplinkMsgHandler;
    @Autowired
    @Lazy
    private LwM2mClientContext clientContext;

    @Autowired
    private LwM2MTelemetryLogService logService;

    ConcurrentMap<String, LwM2MModelConfig> currentModelConfigs;

    @AfterStartUp(order = AfterStartUp.BEFORE_TRANSPORT_SERVICE)
    public void init() {
        List<LwM2MModelConfig> models = modelStore.getAll();
        log.debug("Fetched model configs: {}", models);
        currentModelConfigs = models.stream()
                .collect(Collectors.toConcurrentMap(LwM2MModelConfig::getEndpoint, m -> m, (existing, replacement) -> existing));
    }

    @Override
    public void sendUpdates(LwM2mClient lwM2mClient) {
        LwM2MModelConfig modelConfig = currentModelConfigs.get(lwM2mClient.getEndpoint());
        if (modelConfig == null || modelConfig.isEmpty()) {
            return;
        }

        doSend(lwM2mClient, modelConfig);
    }

    public void sendUpdates(LwM2mClient lwM2mClient, LwM2MModelConfig newModelConfig) {
        String endpoint = lwM2mClient.getEndpoint();
        LwM2MModelConfig modelConfig = currentModelConfigs.get(endpoint);
        if (modelConfig == null || modelConfig.isEmpty()) {
            modelConfig = newModelConfig;
            log.warn("sendUpdates: [{}]", modelConfig);
            currentModelConfigs.put(endpoint, modelConfig);
        } else {
            modelConfig.merge(newModelConfig);
        }

        if (lwM2mClient.isAsleep()) {
            modelStore.put(modelConfig);
        } else {
            doSend(lwM2mClient, modelConfig);
        }
    }

    private void doSend(LwM2mClient lwM2mClient, LwM2MModelConfig modelConfig) {
        log.trace("Send LwM2M Model updates: [{}]", modelConfig);

        String endpoint = lwM2mClient.getEndpoint();

        Map<String, ObjectAttributes> attrToAdd = modelConfig.getAttributesToAdd();
        attrToAdd.forEach((id, attributes) -> {
            ScLwM2MWriteAttributesRequest request = ScLwM2MWriteAttributesRequest.builder().versionedId(id)
                    .attributes(attributes)
                    .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
            downlinkMsgHandler.sendWriteAttributesRequest(lwM2mClient, request,
                    createDownlinkProxyCallback(() -> {
                        attrToAdd.remove(id);
                        if (modelConfig.isEmpty()) {
                            modelStore.remove(endpoint);
                        }
                    }, new ScLwM2MWriteAttributesCallback(logService, lwM2mClient, id))
            );
        });

        Set<String> attrToRemove = modelConfig.getAttributesToRemove();
        attrToRemove.forEach((id) -> {
            ScLwM2MWriteAttributesRequest request = ScLwM2MWriteAttributesRequest.builder().versionedId(id)
                    .attributes(new ObjectAttributes())
                    .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
            downlinkMsgHandler.sendWriteAttributesRequest(lwM2mClient, request,
                    createDownlinkProxyCallback(() -> {
                        attrToRemove.remove(id);
                        if (modelConfig.isEmpty()) {
                            modelStore.remove(endpoint);
                        }
                    }, new ScLwM2MWriteAttributesCallback(logService, lwM2mClient, id))
            );
        });

        Set<String> toRead = modelConfig.getToRead();
        toRead.forEach(id -> {
            ScLwM2MReadRequest request = ScLwM2MReadRequest.builder().versionedId(id)
                    .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
            downlinkMsgHandler.sendReadRequest(lwM2mClient, request,
                    createDownlinkProxyCallback(() -> {
                        toRead.remove(id);
                        if (modelConfig.isEmpty()) {
                            modelStore.remove(endpoint);
                        }
                    }, new ScLwM2MReadCallback(uplinkMsgHandler, logService, lwM2mClient, id))
            );
        });

        // update observe
        if (!modelConfig.getObserveStrategyOld().equals(modelConfig.getObserveStrategyNew())
            || !modelConfig.getToCancelObserve().isEmpty() || !modelConfig.getToObserve().isEmpty()) {
            this.doSendCancelObserve(lwM2mClient, modelConfig);
        }
    }

    private void doSendCancelObserve(LwM2mClient lwM2mClient, LwM2MModelConfig modelConfig) {
        String endpoint = lwM2mClient.getEndpoint();
        if (SINGLE.equals(modelConfig.getObserveStrategyOld()) && SINGLE.equals(modelConfig.getObserveStrategyNew())) {
            Set<String> toCancelObserveClone = ConcurrentHashMap.newKeySet();
            toCancelObserveClone.addAll(modelConfig.getToCancelObserve());
            toCancelObserveClone.forEach(id -> {
                ScLwM2MCancelObserveRequest request = ScLwM2MCancelObserveRequest.builder().versionedId(id)
                        .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
                downlinkMsgHandler.sendCancelObserveRequest(lwM2mClient, request,
                        createDownlinkProxyCallback(() -> {
                            modelConfig.getToCancelObserve().remove(id);
                            if (modelConfig.isEmpty()) {
                                modelStore.remove(endpoint);
                            }
                        }, new ScLwM2MCancelObserveCallback(logService, lwM2mClient, id))
                );
            });
            this.doSendObserve(lwM2mClient, modelConfig);
        } else  if (COMPOSITE_BY_OBJECT.equals(modelConfig.getObserveStrategyOld()) && COMPOSITE_BY_OBJECT.equals(modelConfig.getObserveStrategyNew())) {
            Map<Integer, String[]> toObserveByObjectToCancelClone = deepCopyConcurrentMap(modelConfig.getToObserveByObjectToCancel());
            toObserveByObjectToCancelClone.forEach((key, ersionedIds) -> {
                ScLwM2MCancelObserveCompositeRequest request = ScLwM2MCancelObserveCompositeRequest.builder().versionedIds(ersionedIds)
                        .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
                downlinkMsgHandler.sendCancelObserveCompositeRequest(lwM2mClient, request,
                        createDownlinkProxyCallback(() -> {
                            modelConfig.getToObserveByObjectToCancel().remove(key);
                            if (modelConfig.isEmpty()) {
                                modelStore.remove(endpoint);
                            }
                        }, new ScLwM2MCancelObserveCompositeCallback(logService, lwM2mClient, ersionedIds))
                );
            });
            this.doSendObserve(lwM2mClient, modelConfig);
        } else {
            // cancelAll - response - ok
            ScLwM2MCancelAllRequest request = ScLwM2MCancelAllRequest.builder()
                    .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
            downlinkMsgHandler.sendCancelObserveAllRequest(lwM2mClient, request,
                    createDownlinkProxyCallback(() -> {
                        modelConfig.getToCancelObserve().clear();
                        modelStore.remove(endpoint);
                        this.doSendObserve(lwM2mClient, modelConfig);
                    }, new ScLwM2MCancelAllObserveCallback(logService, lwM2mClient))
            );
        }
    }

    private void doSendObserve (LwM2mClient lwM2mClient, LwM2MModelConfig modelConfig) {
        String endpoint = lwM2mClient.getEndpoint();
        if (SINGLE.equals(modelConfig.getObserveStrategyNew())) {
            Set<String> toObserveClone = ConcurrentHashMap.newKeySet();
            toObserveClone.addAll(modelConfig.getToObserve());
            toObserveClone.forEach(id -> {
                ScLwM2MObserveRequest request = ScLwM2MObserveRequest.builder().versionedId(id)
                        .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
                downlinkMsgHandler.sendObserveRequest(lwM2mClient, request,
                        createDownlinkProxyCallback(() -> {
                            modelConfig.getToObserve().remove(id);
                            if (modelConfig.isEmpty()) {
                                modelStore.remove(endpoint);
                            }
                        }, new ScLwM2MObserveCallback(uplinkMsgHandler, logService, lwM2mClient, id))
                );
            });
        } else if (COMPOSITE_BY_OBJECT.equals(modelConfig.getObserveStrategyNew())){
            Map<Integer, String[]> toObserveByObjectClone = deepCopyConcurrentMap(modelConfig.getToObserveByObject());
            toObserveByObjectClone.forEach((key, ersionedIds) -> {
                ScLwM2MObserveCompositeRequest request = ScLwM2MObserveCompositeRequest.builder().versionedIds(ersionedIds)
                        .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
                downlinkMsgHandler.sendObserveCompositeRequest(lwM2mClient, request,
                        createDownlinkProxyCallback(() -> {
                            modelConfig.getToObserveByObject().remove(key);
                            if (modelConfig.isEmpty()) {
                                modelStore.remove(endpoint);
                            }
                        }, new ScLwM2MObserveCompositeCallback(uplinkMsgHandler, logService, lwM2mClient, ersionedIds))
                );
            });
        } else { // COMPOSITE_ALL
            String [] versionedIds = modelConfig.getToObserve().toArray(new String[0]);
            ScLwM2MObserveCompositeRequest request = ScLwM2MObserveCompositeRequest.builder().versionedIds(versionedIds)
                    .timeout(clientContext.getRequestTimeout(lwM2mClient)).build();
            downlinkMsgHandler.sendObserveCompositeRequest(lwM2mClient, request,
                    createDownlinkProxyCallback(() -> {
                        modelConfig.getToObserve().clear();
                        if (modelConfig.isEmpty()) {
                            modelStore.remove(endpoint);
                        }
                    }, new ScLwM2MObserveCompositeCallback(uplinkMsgHandler, logService, lwM2mClient, versionedIds))
            );
        }
    }

    private <R, T> DownlinkRequestCallback<R, T> createDownlinkProxyCallback(Runnable processRemove, DownlinkRequestCallback<R, T> callback) {
        return new DownlinkRequestCallback<>() {
            @Override
            public void onSuccess(R request, T response) {
                processRemove.run();
                callback.onSuccess(request, response);
            }

            @Override
            public void onValidationError(String params, String msg) {
                processRemove.run();
                callback.onValidationError(params, msg);
            }

            @Override
            public void onError(String params, Exception e) {
                try {
                    if (e instanceof TimeoutException) {
                        return;
                    }
                    processRemove.run();
                } finally {
                    callback.onError(params, e);
                }
            }

        };
    }

    @Override
    public void persistUpdates(String endpoint) {
        LwM2MModelConfig modelConfig = currentModelConfigs.get(endpoint);
        if (modelConfig != null && !modelConfig.isEmpty()) {
            modelStore.put(modelConfig);
        }
    }

    @Override
    public void removeUpdates(String endpoint) {
        currentModelConfigs.remove(endpoint);
        modelStore.remove(endpoint);
    }

    @PreDestroy
    private void destroy() {
        currentModelConfigs.values().forEach(model -> {
            if (model != null && !model.isEmpty()) {
                modelStore.put(model);
            }
        });
    }
}
