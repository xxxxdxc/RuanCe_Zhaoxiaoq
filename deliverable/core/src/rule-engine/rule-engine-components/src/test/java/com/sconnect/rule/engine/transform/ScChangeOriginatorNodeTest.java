// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.transform;

import com.google.common.util.concurrent.FluentFuture;
import com.google.common.util.concurrent.Futures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.common.util.DirectListeningExecutor;
import com.sconnect.rule.engine.AbstractRuleNodeUpgradeTest;
import com.sconnect.rule.engine.api.RuleEngineAlarmService;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.data.RelationsQuery;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.id.AlarmId;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.EntityRelationsQuery;
import com.sconnect.server.common.data.relation.EntitySearchDirection;
import com.sconnect.server.common.data.relation.RelationEntityTypeFilter;
import com.sconnect.server.common.data.relation.RelationsSearchParameters;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.dao.relation.RelationService;

import java.util.Collections;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static com.google.common.util.concurrent.Futures.immediateFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.never;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;
import static com.sconnect.rule.engine.transform.OriginatorSource.ALARM_ORIGINATOR;
import static com.sconnect.rule.engine.transform.OriginatorSource.CUSTOMER;
import static com.sconnect.rule.engine.transform.OriginatorSource.ENTITY;
import static com.sconnect.rule.engine.transform.OriginatorSource.RELATED;
import static com.sconnect.rule.engine.transform.OriginatorSource.TENANT;

@ExtendWith(MockitoExtension.class)
public class ScChangeOriginatorNodeTest extends AbstractRuleNodeUpgradeTest {

    private final TenantId TENANT_ID = TenantId.fromUUID(UUID.fromString("79830b6d-4f93-49bd-9b5b-d31ce51da77b"));
    private final CustomerId CUSTOMER_ID = new CustomerId(UUID.fromString("c6b2c94b-5517-4f20-bf8e-ae9407eb8a7a"));
    private final DeviceId DEVICE_ID = new DeviceId(UUID.fromString("990605a4-db46-4ed4-942f-e18200453571"));
    private final AssetId ASSET_ID = new AssetId(UUID.fromString("55de3f10-1b55-4950-b711-ed132896b260"));

    private final ListeningExecutor dbExecutor = DirectListeningExecutor.INSTANCE;

    private ScChangeOriginatorNode node;
    private ScChangeOriginatorNodeConfiguration config;

    @Mock
    private ScContext ctxMock;
    @Mock
    private AssetService assetServiceMock;
    @Mock
    private RelationService relationServiceMock;
    @Mock
    private RuleEngineAlarmService alarmServiceMock;
    @Mock
    private EntityService entityServiceMock;

    @BeforeEach
    public void setup() {
        node = new ScChangeOriginatorNode();
        config = new ScChangeOriginatorNodeConfiguration().defaultConfiguration();

        lenient().when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        lenient().when(ctxMock.getDbCallbackExecutor()).thenReturn(dbExecutor);
        lenient().when(ctxMock.getAssetService()).thenReturn(assetServiceMock);
        lenient().when(ctxMock.getRelationService()).thenReturn(relationServiceMock);
        lenient().when(ctxMock.getAlarmService()).thenReturn(alarmServiceMock);
        lenient().when(ctxMock.getEntityService()).thenReturn(entityServiceMock);
    }

    @Test
    public void verifyDefaultConfig() {
        var config = new ScChangeOriginatorNodeConfiguration().defaultConfiguration();
        assertThat(config.getOriginatorSource()).isEqualTo(CUSTOMER);
        RelationsQuery relationsQuery = new RelationsQuery();
        relationsQuery.setDirection(EntitySearchDirection.FROM);
        relationsQuery.setMaxLevel(1);
        RelationEntityTypeFilter relationEntityTypeFilter = new RelationEntityTypeFilter(EntityRelation.CONTAINS_TYPE, Collections.emptyList());
        relationsQuery.setFilters(Collections.singletonList(relationEntityTypeFilter));
        assertThat(config.getRelationsQuery()).isEqualTo(relationsQuery);
        assertThat(config.getEntityType()).isNull();
        assertThat(config.getEntityNamePattern()).isNull();
    }

    @Test
    public void givenRelatedSourceIsNull_whenInit_thenThrowsException() {
        config.setOriginatorSource(null);

        assertThatThrownBy(() -> node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Originator source should be specified.");
    }

    @Test
    public void givenRelatedSourceAndRelatedQueryIsNull_whenInit_thenThrowsException() {
        config.setOriginatorSource(RELATED);
        config.setRelationsQuery(null);

        assertThatThrownBy(() -> node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Relations query should be specified if 'Related entity' source is selected.");
    }

    @Test
    public void givenEntitySourceAndEntityTypeIsNull_whenInit_thenThrowsException() {
        config.setOriginatorSource(ENTITY);
        config.setEntityType(null);

        assertThatThrownBy(() -> node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Entity type should be specified if 'Entity by name pattern' source is selected.");
    }

    @ParameterizedTest
    @NullAndEmptySource
    public void givenEntitySourceAndEntityNamePatternIsEmpty_whenInit_thenThrowsException(String entityName) {
        config.setOriginatorSource(ENTITY);
        config.setEntityType(EntityType.DEVICE.name());
        config.setEntityNamePattern(entityName);

        assertThatThrownBy(() -> node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Name pattern should be specified if 'Entity by name pattern' source is selected.");
    }

    @Test
    public void givenEntitySourceAndUnexpectedEntityType_whenInit_thenThrowsException() {
        config.setOriginatorSource(ENTITY);
        config.setEntityType(EntityType.TENANT.name());
        config.setEntityNamePattern("tenant-A");

        assertThatThrownBy(() -> node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unexpected entity type TENANT");
    }

    @Test
    @DisplayName("""
            Given a device assigned to a customer and node configured to change originator to customer,
            when processing the message,
            then should change message originator from device to customer""")
    public void givenDeviceAssignedToCustomer_whenProcessingMessage_thenChangesOriginatorToCustomer() throws ScNodeException {
        // GIVEN
        var device = new Device(DEVICE_ID);
        device.setCustomerId(CUSTOMER_ID);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        ScMsg expectedMsg = msg.transform()
                .originator(CUSTOMER_ID)
                .build();

        given(entityServiceMock.fetchEntityCustomerIdAsync(TENANT_ID, device.getId())).willReturn(
                FluentFuture.from(immediateFuture(Optional.of(CUSTOMER_ID)))
        );

        given(ctxMock.transformMsgOriginator(any(ScMsg.class), any(EntityId.class))).willReturn(expectedMsg);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        // WHEN
        node.onMsg(ctxMock, msg);

        // THEN
        then(ctxMock).should().transformMsgOriginator(msg, CUSTOMER_ID);
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
    }

    @Test
    @DisplayName("""
            Given a customer as message originator and node configured to change originator to customer,
            when processing the message,
            then should keep the customer as originator""")
    public void givenCustomerAsOriginator_whenProcessingMessage_thenKeepsCustomerAsOriginator() throws ScNodeException {
        // GIVEN
        config.setPreserveOriginatorIfCustomer(true);

        var customer = new Customer(CUSTOMER_ID);

        var msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(customer.getId())
                .metaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        // WHEN
        node.onMsg(ctxMock, msg);

        // THEN
        var actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());

        assertThat(actualMsg.getValue().getOriginator()).isEqualTo(msg.getOriginator());
    }

    @Test
    public void givenOriginatorSourceIsCustomerAndParentCustomerExists_whenOnMsg_thenTransformMsgOriginatorToParentCustomerAndTellSuccess() throws ScNodeException {
        Customer customer = new Customer(CUSTOMER_ID);
        CustomerId parentCustomerId = new CustomerId(UUID.fromString("21ea2aae-c733-4ed1-bfa6-01a2977e8d30"));
        customer.setParentCustomerId(parentCustomerId);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(CUSTOMER_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        ScMsg expectedMsg = msg.transform()
                .originator(parentCustomerId)
                .build();

        given(entityServiceMock.fetchEntityCustomerIdAsync(TENANT_ID, customer.getId())).willReturn(
                FluentFuture.from(immediateFuture(Optional.of(customer.getParentCustomerId())))
        );

        given(ctxMock.transformMsgOriginator(any(ScMsg.class), any(EntityId.class))).willReturn(expectedMsg);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        then(ctxMock).should().transformMsgOriginator(msg, parentCustomerId);
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
    }

    @Test
    public void givenOriginatorSourceIsCustomerAndParentCustomerDoesNotExist_whenOnMsg_thenTellFailure() throws ScNodeException {
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(CUSTOMER_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();

        given(entityServiceMock.fetchEntityCustomerIdAsync(TENANT_ID, CUSTOMER_ID)).willReturn(
                FluentFuture.from(immediateFuture(Optional.of(new CustomerId(EntityId.NULL_UUID))))
        );

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        ArgumentCaptor<Throwable> throwable = ArgumentCaptor.forClass(Throwable.class);
        then(ctxMock).should().tellFailure(eq(msg), throwable.capture());
        assertThat(throwable.getValue()).isInstanceOf(NoSuchElementException.class).hasMessage("Failed to find new originator!");
    }

    @Test
    public void givenOriginatorSourceIsCustomerAndPreserveOriginatorIfCustomerIsTrue_whenOnMsg_thenPreserveMsgOriginatorAndTellSuccess() throws ScNodeException {
        config.setPreserveOriginatorIfCustomer(true);
        Customer customer = new Customer(CUSTOMER_ID);
        CustomerId parentCustomerId = new CustomerId(UUID.fromString("21ea2aae-c733-4ed1-bfa6-01a2977e8d30"));
        customer.setParentCustomerId(parentCustomerId);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(CUSTOMER_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        then(ctxMock).should(never()).transformMsgOriginator(any(ScMsg.class), any(EntityId.class));
        then(ctxMock).should().tellSuccess(msg);
    }

    @Test
    public void givenOriginatorSourceIsTenant_whenOnMsg_thenTellSuccess() throws ScNodeException {
        config.setOriginatorSource(TENANT);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(ASSET_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        ScMsg expectedMsg = msg.transform()
                .originator(TENANT_ID)
                .build();

        given(ctxMock.transformMsgOriginator(any(ScMsg.class), any(EntityId.class))).willReturn(expectedMsg);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        then(ctxMock).should().transformMsgOriginator(msg, TENANT_ID);
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
    }

    @Test
    public void givenOriginatorSourceIsRelatedAndNewOriginatorIsNull_whenOnMsg_thenTellFailure() throws ScNodeException {
        config.setOriginatorSource(RELATED);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(ASSET_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();

        given(relationServiceMock.findByQuery(any(TenantId.class), any(EntityRelationsQuery.class))).willReturn(Futures.immediateFuture(Collections.emptyList()));

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        var query = new EntityRelationsQuery();
        var relationsQuery = config.getRelationsQuery();
        var parameters = new RelationsSearchParameters(
                ASSET_ID,
                relationsQuery.getDirection(),
                relationsQuery.getMaxLevel(),
                relationsQuery.isFetchLastLevelOnly()
        );
        query.setParameters(parameters);
        query.setFilters(relationsQuery.getFilters());
        then(relationServiceMock).should().findByQuery(TENANT_ID, query);
        ArgumentCaptor<Throwable> throwable = ArgumentCaptor.forClass(Throwable.class);
        then(ctxMock).should().tellFailure(eq(msg), throwable.capture());
        assertThat(throwable.getValue()).isInstanceOf(NoSuchElementException.class).hasMessage("Failed to find new originator!");
    }

    @Test
    public void givenOriginatorSourceIsAlarmOriginator_whenOnMsg_thenTellSuccess() throws ScNodeException {
        config.setOriginatorSource(ALARM_ORIGINATOR);

        AlarmId alarmId = new AlarmId(UUID.fromString("6b43f694-cb5f-4199-9023-e9e40eeb82dd"));
        Alarm alarm = new Alarm(alarmId);
        alarm.setOriginator(DEVICE_ID);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.ALARM)
                .originator(alarmId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        ScMsg expectedMsg = msg.transform()
                .originator(DEVICE_ID)
                .build();

        given(alarmServiceMock.findAlarmByIdAsync(any(TenantId.class), any(AlarmId.class))).willReturn(Futures.immediateFuture(alarm));
        given(ctxMock.transformMsgOriginator(any(ScMsg.class), any(EntityId.class))).willReturn(expectedMsg);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        then(alarmServiceMock).should().findAlarmByIdAsync(TENANT_ID, alarmId);
        then(ctxMock).should().transformMsgOriginator(msg, DEVICE_ID);
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
    }

    @ParameterizedTest
    @MethodSource
    public void givenOriginatorSourceIsEntity_whenOnMsg_thenTellSuccess(String entityNamePattern, ScMsgMetaData metaData, String data) throws ScNodeException {
        config.setOriginatorSource(ENTITY);
        config.setEntityType(EntityType.ASSET.name());
        config.setEntityNamePattern(entityNamePattern);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metaData)
                .data(data)
                .build();
        ScMsg expectedMsg = msg.transform()
                .originator(ASSET_ID)
                .build();

        given(assetServiceMock.findAssetByTenantIdAndName(any(TenantId.class), any(String.class))).willReturn(new Asset(ASSET_ID));
        given(ctxMock.transformMsgOriginator(any(ScMsg.class), any(EntityId.class))).willReturn(expectedMsg);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        String expectedEntityName = ScNodeUtils.processPattern(entityNamePattern, msg);
        then(assetServiceMock).should().findAssetByTenantIdAndName(TENANT_ID, expectedEntityName);
        then(ctxMock).should().transformMsgOriginator(msg, ASSET_ID);
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
    }

    private static Stream<Arguments> givenOriginatorSourceIsEntity_whenOnMsg_thenTellSuccess() {
        return Stream.of(
                Arguments.of("test-asset", ScMsgMetaData.EMPTY, ScMsg.EMPTY_JSON_OBJECT),
                Arguments.of("${md-name-pattern}", new ScMsgMetaData(Map.of("md-name-pattern", "md-test-asset")), ScMsg.EMPTY_JSON_OBJECT),
                Arguments.of("${msg-name-pattern}", ScMsgMetaData.EMPTY, "{\"msg-name-pattern\":\"msg-test-asset\"}")
        );
    }

    @Test
    public void givenOriginatorSourceIsEntityAndEntityCouldNotFound_whenOnMsg_thenTellFailure() throws ScNodeException {
        config.setOriginatorSource(ENTITY);
        config.setEntityType(EntityType.ASSET.name());
        config.setEntityNamePattern("${md-name-pattern}");

        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("md-name-pattern", "test-asset");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metaData)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();

        given(assetServiceMock.findAssetByTenantIdAndName(any(TenantId.class), any(String.class))).willReturn(null);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        node.onMsg(ctxMock, msg);

        ArgumentCaptor<Throwable> throwable = ArgumentCaptor.forClass(Throwable.class);
        then(ctxMock).should().tellFailure(eq(msg), throwable.capture());
        assertThat(throwable.getValue()).isInstanceOf(IllegalStateException.class).hasMessage("Failed to find asset with name 'test-asset'!");
    }

    private static Stream<Arguments> givenFromVersionAndConfig_whenUpgrade_thenVerifyHasChangesAndConfig() {
        return Stream.of(
                // default config for version 0
                Arguments.of(0,
                        "{\"relationsQuery\": {\"direction\": \"FROM\",\"maxLevel\": 1,\"filters\": [{\"relationType\": \"Contains\",\"entityTypes\": []}],\"fetchLastLevelOnly\": false},\"originatorSource\": \"CUSTOMER\"}",
                        true,
                        "{\"relationsQuery\": {\"direction\": \"FROM\",\"maxLevel\": 1,\"filters\": [{\"relationType\": \"Contains\",\"entityTypes\": []}],\"fetchLastLevelOnly\": false},\"originatorSource\": \"CUSTOMER\",\"preserveOriginatorIfCustomer\": true}"),
                // default config for version 1 with upgrade from version 0
                Arguments.of(0,
                        "{\"relationsQuery\": {\"direction\": \"FROM\",\"maxLevel\": 1,\"filters\": [{\"relationType\": \"Contains\",\"entityTypes\": []}],\"fetchLastLevelOnly\": false},\"originatorSource\": \"CUSTOMER\",\"preserveOriginatorIfCustomer\": false}",
                        false,
                        "{\"relationsQuery\": {\"direction\": \"FROM\",\"maxLevel\": 1,\"filters\": [{\"relationType\": \"Contains\",\"entityTypes\": []}],\"fetchLastLevelOnly\": false},\"originatorSource\": \"CUSTOMER\",\"preserveOriginatorIfCustomer\": false}")
        );
    }

    @Override
    protected ScNode getTestNode() {
        return this.node;
    }

}
