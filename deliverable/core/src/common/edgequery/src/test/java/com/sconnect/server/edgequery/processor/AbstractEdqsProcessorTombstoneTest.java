// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.processor;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryObjectKey;
import com.sconnect.server.edgequery.repo.EdgeQueryRepository;
import com.sconnect.server.edgequery.state.EdgeQueryPartitionService;
import com.sconnect.server.edgequery.state.EdgeQueryStateService;
import com.sconnect.server.edgequery.util.EdgeQueryMapper;
import com.sconnect.server.edgequery.util.VersionsStore;
import com.sconnect.server.gen.transport.TransportProtos.EdgeQueryEventMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.edgequery.EdgeQueryExecutors;
import com.sconnect.server.queue.edgequery.EdgeQueryQueueFactory;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Shared harness for the tombstone tests: builds a real {@link EdgeQueryProcessor} over mocked collaborators, injects
 * a fresh {@link VersionsStore} into its private field, stubs the mapper so every event resolves to the subclass's
 * single {@link #objectKey()}, and provides the parameterized {@link #event} builder. Keeping the reflective
 * wiring (the {@code versionsStore} field name) in one place means a rename breaks a single class.
 */
abstract class AbstractEdgeQueryProcessorTombstoneTest {

    protected EdgeQueryProcessor processor;
    protected EdgeQueryRepository repository;
    protected VersionsStore versionsStore;

    @BeforeEach
    void setUpProcessor() {
        EdgeQueryMapper mapper = mock(EdgeQueryMapper.class);
        repository = mock(EdgeQueryRepository.class);
        processor = new EdgeQueryProcessor(
                mock(EdgeQueryQueueFactory.class), mapper, repository, mock(EdgeQueryConfig.class),
                mock(EdgeQueryExecutors.class), mock(EdgeQueryPartitionService.class), mock(DiscoveryService.class),
                mock(TopicService.class), mock(ConfigurableApplicationContext.class), mock(EdgeQueryStateService.class));

        versionsStore = new VersionsStore(60);
        ReflectionTestUtils.setField(processor, "versionsStore", versionsStore);

        EdgeQueryObject object = mock(EdgeQueryObject.class);
        when(mapper.deserialize(any(ObjectType.class), any(), anyBoolean())).thenReturn(object);
        when(mapper.getKey(any())).thenReturn(objectKey());
    }

    @AfterEach
    void tearDownProcessor() {
        versionsStore.shutdown();
    }

    /**
     * The single {@link EdgeQueryObjectKey} every event built by the subclass resolves to.
     */
    protected abstract EdgeQueryObjectKey objectKey();

    protected static ToEdgeQueryMsg event(ObjectType objectType, EdgeQueryEventType eventType, long version, boolean versionsResetOnDelete) {
        EdgeQueryEventMsg eventMsg = EdgeQueryEventMsg.newBuilder()
                .setObjectType(objectType.name())
                .setEventType(eventType.name())
                .setVersion(version)
                .setVersionsResetOnDelete(versionsResetOnDelete)
                .setData(ByteString.EMPTY)
                .build();
        return ToEdgeQueryMsg.newBuilder().setEventMsg(eventMsg).build();
    }

}
