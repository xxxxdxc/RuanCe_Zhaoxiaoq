// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.geo;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.geo.Coordinates;
import com.sconnect.common.util.geo.PerimeterType;
import com.sconnect.common.util.geo.RangeUnit;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ScGpsGeofencingFilterNodeTest {

    private static final double CIRCLE_RANGE = 1.0;
    private static final Coordinates CIRCLE_CENTER = new Coordinates(49.0384, 31.4513);
    private static final Coordinates POINT_INSIDE_CIRCLE = new Coordinates(49.0354, 31.4513); // distance from center: 0.334 km
    private static final Coordinates POINT_OUTSIDE_CIRCLE = new Coordinates(49.0284, 31.4513); // distance from center: 1.112 km

    private ScContext ctx;
    private ScGpsGeofencingFilterNode node;

    @BeforeEach
    void setUp() {
        ctx = mock(ScContext.class);
        node = new ScGpsGeofencingFilterNode();
    }

    @AfterEach
    void tearDown() {
        node.destroy();
    }

    // Exception tests

    @Test
    void givenDefaultConfig_whenOnMsg_thenExceptionInvalidMsg() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getEmptyArrayScMsg(deviceId);

        // WHEN
        var exception = assertThrows(ScNodeException.class, () -> node.onMsg(ctx, msg));

        // THEN
        assertThat(exception.getMessage()).isEqualTo("Incoming Message is not a valid JSON object!");
    }

    @Test
    void givenDefaultConfig_whenOnMsg_thenExceptionMissingPerimeterDefinitionNewVersion() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLatitude(), GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLongitude());

        // WHEN
        var exception = assertThrows(ScNodeException.class, () -> node.onMsg(ctx, msg));

        // THEN
        assertThat(exception.getMessage()).isEqualTo("Missing perimeter definition!");
    }

    @Test
    void givenTypePolygonAndConfigWithoutPerimeterKeyName_whenOnMsg_thenExceptionMissingPerimeterDefinitionOldVersion() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterKeyName(null);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLatitude(), GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLongitude());

        // WHEN
        var exception = assertThrows(ScNodeException.class, () -> node.onMsg(ctx, msg));

        // THEN
        assertThat(exception.getMessage()).isEqualTo("Missing perimeter definition!");
    }

    // Polygon tests

    @Test
    void givenTypePolygonAndConfigWithoutPerimeterKeyName_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterKeyName(null);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForOldVersionPolygonPerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLatitude(), GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypePolygonAndConfigWithoutPerimeterKeyName_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterKeyName(null);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForOldVersionPolygonPerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLatitude(), GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenDefaultConfig_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForNewVersionPolygonPerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLatitude(), GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenDefaultConfig_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForNewVersionPolygonPerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLatitude(), GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypePolygonAndConfigWithPolygonDefined_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setFetchPerimeterInfoFromMessageMetadata(false);
        config.setPolygonsDefinition(GeoUtilTest.SIMPLE_RECT);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLatitude(), GeoUtilTest.POINT_INSIDE_SIMPLE_RECT_CENTER.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypePolygonAndConfigWithPolygonDefined_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setFetchPerimeterInfoFromMessageMetadata(false);
        config.setPolygonsDefinition(GeoUtilTest.SIMPLE_RECT);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLatitude(), GeoUtilTest.POINT_OUTSIDE_SIMPLE_RECT.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    private ScMsgMetaData getMetadataForOldVersionPolygonPerimeter() {
        var metadata = new ScMsgMetaData();
        metadata.putValue("perimeter", GeoUtilTest.SIMPLE_RECT);
        return metadata;
    }

    private ScMsgMetaData getMetadataForNewVersionPolygonPerimeter() {
        var metadata = new ScMsgMetaData();
        metadata.putValue("ss_perimeter", GeoUtilTest.SIMPLE_RECT);
        return metadata;
    }

    // Circle tests

    @Test
    void givenTypeCircleAndConfigWithoutPerimeterKeyName_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterKeyName(null);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForOldVersionCirclePerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                POINT_INSIDE_CIRCLE.getLatitude(), POINT_INSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypeCircleAndConfigWithoutPerimeterKeyName_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterKeyName(null);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForOldVersionCirclePerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                POINT_OUTSIDE_CIRCLE.getLatitude(), POINT_OUTSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypeCircle_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterType(PerimeterType.CIRCLE);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForNewVersionCirclePerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                POINT_INSIDE_CIRCLE.getLatitude(), POINT_INSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypeCircle_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setPerimeterType(PerimeterType.CIRCLE);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsgMetaData metadata = getMetadataForNewVersionCirclePerimeter();
        ScMsg msg = getScMsg(deviceId, metadata,
                POINT_OUTSIDE_CIRCLE.getLatitude(), POINT_OUTSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypeCircleAndConfigWithCircleDefined_whenOnMsg_thenTrue() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setFetchPerimeterInfoFromMessageMetadata(false);
        config.setPerimeterType(PerimeterType.CIRCLE);
        config.setCenterLatitude(CIRCLE_CENTER.getLatitude());
        config.setCenterLongitude(CIRCLE_CENTER.getLongitude());
        config.setRange(CIRCLE_RANGE);
        config.setRangeUnit(RangeUnit.KILOMETER);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                POINT_INSIDE_CIRCLE.getLatitude(), POINT_INSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenTypeCircleAndConfigWithCircleDefined_whenOnMsg_thenFalse() throws ScNodeException {
        // GIVEN
        var config = new ScGpsGeofencingFilterNodeConfiguration().defaultConfiguration();
        config.setFetchPerimeterInfoFromMessageMetadata(false);
        config.setPerimeterType(PerimeterType.CIRCLE);
        config.setCenterLatitude(CIRCLE_CENTER.getLatitude());
        config.setCenterLongitude(CIRCLE_CENTER.getLongitude());
        config.setRange(CIRCLE_RANGE);
        config.setRangeUnit(RangeUnit.KILOMETER);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        ScMsg msg = getScMsg(deviceId, ScMsgMetaData.EMPTY,
                POINT_OUTSIDE_CIRCLE.getLatitude(), POINT_OUTSIDE_CIRCLE.getLongitude());

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    private ScMsgMetaData getMetadataForOldVersionCirclePerimeter() {
        var metadata = new ScMsgMetaData();
        metadata.putValue("centerLatitude", String.valueOf(CIRCLE_CENTER.getLatitude()));
        metadata.putValue("centerLongitude", String.valueOf(CIRCLE_CENTER.getLongitude()));
        metadata.putValue("range", String.valueOf(CIRCLE_RANGE));
        metadata.putValue("rangeUnit", String.valueOf(RangeUnit.KILOMETER));
        return metadata;
    }

    private ScMsgMetaData getMetadataForNewVersionCirclePerimeter() {
        ObjectNode perimeter = JacksonUtil.newObjectNode();
        perimeter.put("latitude", CIRCLE_CENTER.getLatitude());
        perimeter.put("longitude", CIRCLE_CENTER.getLongitude());
        perimeter.put("radius", CIRCLE_RANGE);
        perimeter.put("radiusUnit", String.valueOf(RangeUnit.KILOMETER));
        var metadata = new ScMsgMetaData();
        metadata.putValue("ss_perimeter", JacksonUtil.toString(perimeter));
        return metadata;
    }

    private ScMsg getScMsg(EntityId entityId, ScMsgMetaData metadata, double latitude, double longitude) {
        String data = "{\"latitude\": " + latitude + ", \"longitude\": " + longitude + "}";
        return ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(entityId)
                .copyMetaData(metadata)
                .data(data)
                .build();
    }

    private ScMsg getEmptyArrayScMsg(EntityId entityId) {
        return ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(entityId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_ARRAY)
                .build();
    }

}
