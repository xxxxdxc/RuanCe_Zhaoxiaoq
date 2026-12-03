// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.repo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.edgequery.fields.DeviceFields;
import com.sconnect.server.common.data.edgequery.fields.DeviceProfileFields;
import com.sconnect.server.common.data.query.BooleanFilterPredicate;
import com.sconnect.server.common.data.query.BooleanFilterPredicate.BooleanOperation;
import com.sconnect.server.common.data.query.ComplexFilterPredicate;
import com.sconnect.server.common.data.query.ComplexOperation;
import com.sconnect.server.common.data.query.EntityKeyType;
import com.sconnect.server.common.data.query.EntityKeyValueType;
import com.sconnect.server.common.data.query.FilterPredicateValue;
import com.sconnect.server.common.data.query.NumericFilterPredicate;
import com.sconnect.server.common.data.query.NumericFilterPredicate.NumericOperation;
import com.sconnect.server.common.data.query.StringFilterPredicate;
import com.sconnect.server.common.data.query.StringFilterPredicate.StringOperation;
import com.sconnect.server.edgequery.data.DeviceData;
import com.sconnect.server.edgequery.data.EntityProfileData;
import com.sconnect.server.edgequery.data.dp.BoolDataPoint;
import com.sconnect.server.edgequery.data.dp.DoubleDataPoint;
import com.sconnect.server.edgequery.data.dp.LongDataPoint;
import com.sconnect.server.edgequery.data.dp.StringDataPoint;
import com.sconnect.server.edgequery.query.DataKey;
import com.sconnect.server.edgequery.query.EdgeQueryFilter;
import com.sconnect.server.edgequery.util.RepositoryUtils;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;


public class RepositoryUtilsTest {

    private static Stream<Arguments> deviceNameFilters() {
        return Stream.of(Arguments.of(null, getNameFilter(StringOperation.STARTS_WITH, "lora"), true),
                Arguments.of("loranet device 123", getNameFilter(StringOperation.STARTS_WITH, "lora"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "ra"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "123"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "device"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.EQUAL, "loranet 123"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.EQUAL, "loranet "), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_EQUAL, "loranet"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_EQUAL, "loranet 123"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loranet"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loranet123"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_CONTAINS, "loranet123"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_CONTAINS, "loranet"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.IN, "loranet 123, loranet 124"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.IN, "loranet 125, loranet 126"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_IN, "loranet 125, loranet 126"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.NOT_IN, "loranet 123, loranet 126"), false),

                // Basic CONTAINS
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "%loranet"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loranet%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "%ranet%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "%123"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "%loranx%"), false),

                // Basic STARTS_WITH
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "loranet%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "lora%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "lorax%"), false),

                // Basic ENDS_WITH
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "%123"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "%23"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "%124"), false),

                // CONTAINS with _
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loranet_123"), true), // '_' = ' '
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loranet_12_"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "loran_t%"), true),

                // STARTS_WITH with _
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "loranet_"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "lora__t%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.STARTS_WITH, "lor_net%"), true),

                // ENDS_WITH with _
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "_23"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "_2_"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.ENDS_WITH, "_3"), true),

                // Mixed patterns
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "lora__t 1%"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "lora%net%3"), true),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "%o_anet%2_3"), false),
                Arguments.of("loranet 123", getNameFilter(StringOperation.CONTAINS, "lora___ ___"), true)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceNameFilters")
    public void testFilterByDeviceName(String deviceName, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(deviceName).build());
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> createdTimeFilters() {
        return Stream.of(Arguments.of(1000, getCreatedTimeFilter(NumericOperation.EQUAL, 1000), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.EQUAL, 1001), false),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.NOT_EQUAL, 1000), false),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.NOT_EQUAL, 1001), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.GREATER, 999), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.GREATER, 1000), false),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.GREATER_OR_EQUAL, 1000), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.GREATER_OR_EQUAL, 1001), false),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.LESS, 1001), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.LESS, 1000), false),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.LESS_OR_EQUAL, 1000), true),
                Arguments.of(1000, getCreatedTimeFilter(NumericOperation.LESS_OR_EQUAL, 999), false)
        );
    }

    @ParameterizedTest
    @MethodSource("createdTimeFilters")
    public void testFilterDevicesByCreatedTime(long createdTime, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().createdTime(createdTime).build());

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> deviceNameAndTypeFilter() {
        return Stream.of(
                Arguments.of("loranet 123", "thermostat", List.of(getNameFilter(StringOperation.STARTS_WITH, "lo"), getTypeFilter(StringOperation.EQUAL, "thermostat")), true),
                Arguments.of("loranet 123", "thermostat", List.of(getNameFilter(StringOperation.STARTS_WITH, "net"), getTypeFilter(StringOperation.EQUAL, "thermostat")), false),
                Arguments.of("loranet 123", "thermostat", List.of(getNameFilter(StringOperation.STARTS_WITH, "lo"), getTypeFilter(StringOperation.EQUAL, "sensor1")), false),
                Arguments.of("loranet 123", "thermostat", List.of(getNameFilter(StringOperation.STARTS_WITH, "net"), getTypeFilter(StringOperation.EQUAL, "sensor1")), false));
    }

    @ParameterizedTest
    @MethodSource("deviceNameAndTypeFilter")
    public void testFilterByDeviceNameAndDeviceType(String deviceName, String deviceType, List<EdgeQueryFilter> keyFilters, boolean result) {
        UUID deviceProfileId = UUID.randomUUID();
        EntityProfileData deviceProfile = new EntityProfileData(deviceProfileId, EntityType.DEVICE_PROFILE);
        deviceProfile.setFields(DeviceProfileFields.builder().name(deviceType).build());

        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(deviceName).deviceProfileId(deviceProfileId).type(deviceType).build());

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, keyFilters)).isEqualTo(result);
    }

    private static Stream<Arguments> deviceNameComplexFilters() {
        return Stream.of(Arguments.of(null, List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.AND, StringOperation.ENDS_WITH, "123")), true),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.AND, StringOperation.ENDS_WITH, "123")), true),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.AND, StringOperation.ENDS_WITH, "124")), false),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.OR, StringOperation.STARTS_WITH, "net")), true),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "net", ComplexOperation.OR, StringOperation.STARTS_WITH, "the")), false),
                Arguments.of("loranet123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.OR, StringOperation.STARTS_WITH, "the",
                        ComplexOperation.AND, StringOperation.ENDS_WITH, "123")), true),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "net", ComplexOperation.OR, StringOperation.STARTS_WITH, "the",
                        ComplexOperation.OR, StringOperation.ENDS_WITH, "123")), true),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "net", ComplexOperation.OR, StringOperation.STARTS_WITH, "the",
                        ComplexOperation.AND, StringOperation.ENDS_WITH, "123")), false),
                Arguments.of("loranet 123", List.of(getComplexComplexDeviceNameFilter(StringOperation.STARTS_WITH, "lo", ComplexOperation.OR, StringOperation.STARTS_WITH, "the",
                        ComplexOperation.AND, StringOperation.ENDS_WITH, "124")), false)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceNameComplexFilters")
    public void testFilterByDeviceNameComplexFilters(String deviceName, List<EdgeQueryFilter> keyFilters, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(deviceName).build());

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, keyFilters)).isEqualTo(result);
    }

    private static Stream<Arguments> deviceTemperatureFilters() {
        return Stream.of(Arguments.of(22.8, getTemperatureFilter(NumericOperation.EQUAL, 22.8), true),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.EQUAL, 22.9), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.NOT_EQUAL, 22.8), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.NOT_EQUAL, 22.9), true),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.GREATER, 22.0), true),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.GREATER, 23.0), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.GREATER_OR_EQUAL, 22.8), true),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.GREATER_OR_EQUAL, 23.0), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.LESS, 23.0), true),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.LESS, 22.0), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.LESS_OR_EQUAL, 22.0), false),
                Arguments.of(22.8, getTemperatureFilter(NumericOperation.LESS_OR_EQUAL, 22.8), true)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceTemperatureFilters")
    public void testFilterByDeviceTemperature(double tempValue, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), tempValue));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> deviceTemperatureComplexFilters() {
        return Stream.of(Arguments.of(22.8, getComplexTemperatureFilter(NumericOperation.GREATER_OR_EQUAL, 22.8, ComplexOperation.AND, NumericOperation.LESS_OR_EQUAL, 30), true),
                Arguments.of(22.8, getComplexTemperatureFilter(NumericOperation.GREATER, 23.5, ComplexOperation.AND, NumericOperation.LESS_OR_EQUAL, 30), false),
                Arguments.of(22.8, getComplexComplexTemperatureFilter(NumericOperation.GREATER, 22.0, ComplexOperation.AND, NumericOperation.LESS_OR_EQUAL, 30, ComplexOperation.OR, NumericOperation.GREATER, 35), true),
                Arguments.of(22.8, getComplexComplexTemperatureFilter(NumericOperation.GREATER, 22.0, ComplexOperation.AND, NumericOperation.LESS_OR_EQUAL, 30, ComplexOperation.AND, NumericOperation.EQUAL, 22.8), true)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceTemperatureComplexFilters")
    public void testComplexFilterByDeviceTemperature(double tempValue, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), tempValue));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> deviceHumidityFilters() {
        return Stream.of(Arguments.of(60, getHumidityFilter(NumericOperation.EQUAL, 60), true),
                Arguments.of(60, getHumidityFilter(NumericOperation.EQUAL, 61), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.NOT_EQUAL, 60), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.NOT_EQUAL, 61), true),
                Arguments.of(60, getHumidityFilter(NumericOperation.GREATER, 59), true),
                Arguments.of(60, getHumidityFilter(NumericOperation.GREATER, 60), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.GREATER_OR_EQUAL, 60), true),
                Arguments.of(60, getHumidityFilter(NumericOperation.GREATER_OR_EQUAL, 61), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.LESS, 61), true),
                Arguments.of(60, getHumidityFilter(NumericOperation.LESS, 60), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.LESS_OR_EQUAL, 59), false),
                Arguments.of(60, getHumidityFilter(NumericOperation.LESS_OR_EQUAL, 60), true)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceHumidityFilters")
    public void testFilterByDeviceHumidity(long humidityValue, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putTs(6, new LongDataPoint(System.currentTimeMillis(), humidityValue));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> deviceTemperatureAndHumidityFilters() {
        return Stream.of(Arguments.of(22.8, 60, List.of(getTemperatureFilter(NumericOperation.EQUAL, 22.8), getHumidityFilter(NumericOperation.EQUAL, 60)), true),
                Arguments.of(22.8, 60, List.of(getTemperatureFilter(NumericOperation.EQUAL, 22.8), getHumidityFilter(NumericOperation.GREATER_OR_EQUAL, 61)), false),
                Arguments.of(22.8, 60, List.of(getTemperatureFilter(NumericOperation.GREATER, 23), getHumidityFilter(NumericOperation.GREATER_OR_EQUAL, 60)), false),
                Arguments.of(22.8, 60, List.of(getTemperatureFilter(NumericOperation.GREATER_OR_EQUAL, 22.9), getHumidityFilter(NumericOperation.GREATER_OR_EQUAL, 61)), false)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceTemperatureAndHumidityFilters")
    public void testFilterByDeviceTemperatureAndHumidity(double tempValue, long humidityValue, List<EdgeQueryFilter> keyFilters, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), tempValue));
        deviceData.putTs(6, new LongDataPoint(System.currentTimeMillis(), humidityValue));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, keyFilters)).isEqualTo(result);
    }

    private static Stream<Arguments> deviceVersionAttributeFilters() {
        return Stream.of(Arguments.of(true, getActiveAttributeFilter(BooleanOperation.EQUAL, true), true),
                Arguments.of(true, getActiveAttributeFilter(BooleanOperation.EQUAL, false), false),
                Arguments.of(true, getActiveAttributeFilter(BooleanOperation.NOT_EQUAL, true), false),
                Arguments.of(true, getActiveAttributeFilter(BooleanOperation.NOT_EQUAL, false), true)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceVersionAttributeFilters")
    public void testFilterByDeviceVersionAttribute(Boolean active, EdgeQueryFilter keyFilter, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putAttr(2, AttributeScope.SERVER_SCOPE, new BoolDataPoint(System.currentTimeMillis(), active));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(keyFilter))).isEqualTo(result);
    }

    private static Stream<Arguments> deviceActiveAndVersionFilters() {
        return Stream.of(Arguments.of(true, "3.2.1", List.of(getActiveAttributeFilter(BooleanOperation.EQUAL, true), getVersionAttributeFilter(StringOperation.EQUAL, "3.2.1")), true),
                Arguments.of(true, "3.2.1", List.of(getActiveAttributeFilter(BooleanOperation.EQUAL, true), getVersionAttributeFilter(StringOperation.EQUAL, "3.2.2")), false),
                Arguments.of(true, "3.2.1", List.of(getActiveAttributeFilter(BooleanOperation.EQUAL, false), getVersionAttributeFilter(StringOperation.EQUAL, "3.2.1")), false),
                Arguments.of(true, "3.2.1", List.of(getActiveAttributeFilter(BooleanOperation.EQUAL, false), getVersionAttributeFilter(StringOperation.EQUAL, "3.2.2")), false)
        );
    }

    @ParameterizedTest
    @MethodSource("deviceActiveAndVersionFilters")
    public void testFilterByActiveAndVersionAttributes(Boolean active, String version, List<EdgeQueryFilter> keyFilters, boolean result) {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(StringUtils.randomAlphabetic(10)).build());
        deviceData.putAttr(1, AttributeScope.CLIENT_SCOPE, new StringDataPoint(System.currentTimeMillis(), version));
        deviceData.putAttr(2, AttributeScope.SERVER_SCOPE, new BoolDataPoint(System.currentTimeMillis(), active));

        assertThat(RepositoryUtils.checkKeyFilters(deviceData, keyFilters)).isEqualTo(result);
    }

    private static EdgeQueryFilter getVersionAttributeFilter(StringOperation operation, String predicateValue) {
        StringFilterPredicate filterPredicate = new StringFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromString(predicateValue));

        DataKey key = new DataKey(EntityKeyType.CLIENT_ATTRIBUTE, "version", 1);
        return new EdgeQueryFilter(key, EntityKeyValueType.STRING, filterPredicate);
    }


    private static EdgeQueryFilter getActiveAttributeFilter(BooleanOperation operation, boolean predicateValue) {
        BooleanFilterPredicate filterPredicate = new BooleanFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromBoolean(predicateValue));

        DataKey key = new DataKey(EntityKeyType.SERVER_ATTRIBUTE, "active", 2);
        return new EdgeQueryFilter(key, EntityKeyValueType.BOOLEAN, filterPredicate);
    }

    private static EdgeQueryFilter getTemperatureFilter(NumericOperation operation, double predicateValue) {
        return getTimeseriesFilter("temperature", 5, operation, predicateValue);
    }

    private static EdgeQueryFilter getHumidityFilter(NumericOperation operation, double predicateValue) {
        return getTimeseriesFilter("humidity", 6, operation, predicateValue);
    }

    private static EdgeQueryFilter getTimeseriesFilter(String key, Integer keysId, NumericOperation operation, double predicateValue) {
        NumericFilterPredicate filterPredicate = new NumericFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromDouble(predicateValue));

        DataKey newKey = new DataKey(EntityKeyType.TIME_SERIES, key, keysId);
        return new EdgeQueryFilter(newKey, EntityKeyValueType.NUMERIC, filterPredicate);
    }

    private static EdgeQueryFilter getNameFilter(StringOperation operation, String predicateValue) {
        return getStringEntityFieldFilter("name", operation, predicateValue);
    }

    private static EdgeQueryFilter getTypeFilter(StringOperation operation, String predicateValue) {
        return getStringEntityFieldFilter("type", operation, predicateValue);
    }

    private static EdgeQueryFilter getStringEntityFieldFilter(String fieldName, StringOperation operation, String predicateValue) {
        StringFilterPredicate filterPredicate = new StringFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromString(predicateValue));

        DataKey key = new DataKey(EntityKeyType.ENTITY_FIELD, fieldName, 3);
        return new EdgeQueryFilter(key, EntityKeyValueType.STRING, filterPredicate);
    }

    private static EdgeQueryFilter getCreatedTimeFilter(NumericOperation operation, double predicateValue) {
        return getDatetimeEntityFieldFilter("createdTime", operation, predicateValue);
    }

    private static EdgeQueryFilter getDatetimeEntityFieldFilter(String fieldName, NumericOperation operation, double predicateValue) {
        NumericFilterPredicate filterPredicate = new NumericFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromDouble(predicateValue));

        DataKey key = new DataKey(EntityKeyType.ENTITY_FIELD, fieldName, 3);
        return new EdgeQueryFilter(key, EntityKeyValueType.DATE_TIME, filterPredicate);
    }

    private static EdgeQueryFilter getComplexTemperatureFilter(NumericOperation operation, double predicateValue, ComplexOperation complexOperation, NumericOperation operation2, double predicateValue2) {
        ComplexFilterPredicate complexFilterPredicate = getComplexNumericFilterPredicate(operation, predicateValue, complexOperation, operation2, predicateValue2);

        DataKey key = new DataKey(EntityKeyType.TIME_SERIES, "temperature", 5);
        return new EdgeQueryFilter(key, EntityKeyValueType.NUMERIC, complexFilterPredicate);
    }

    private static EdgeQueryFilter getComplexComplexTemperatureFilter(NumericOperation operation, double predicateValue, ComplexOperation complexOperation, NumericOperation operation2, double predicateValue2,
                                                                 ComplexOperation complexOperation2, NumericOperation operation3, double predicateValue3) {
        ComplexFilterPredicate complexFilterPredicate = getComplexNumericFilterPredicate(operation, predicateValue, complexOperation, operation2, predicateValue2);

        NumericFilterPredicate filterPredicate = new NumericFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromDouble(predicateValue));

        ComplexFilterPredicate mainComplexFilterPredicate = new ComplexFilterPredicate();
        mainComplexFilterPredicate.setOperation(complexOperation2);
        mainComplexFilterPredicate.setPredicates(List.of(complexFilterPredicate, filterPredicate));

        DataKey key = new DataKey(EntityKeyType.TIME_SERIES, "temperature", 5);
        return new EdgeQueryFilter(key, EntityKeyValueType.NUMERIC, mainComplexFilterPredicate);
    }

    private static ComplexFilterPredicate getComplexNumericFilterPredicate(NumericOperation operation, double predicateValue, ComplexOperation complexOperation, NumericOperation operation2, double predicateValue2) {
        NumericFilterPredicate filterPredicate = new NumericFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromDouble(predicateValue));

        NumericFilterPredicate filterPredicate2 = new NumericFilterPredicate();
        filterPredicate2.setOperation(operation2);
        filterPredicate2.setValue(FilterPredicateValue.fromDouble(predicateValue2));

        ComplexFilterPredicate complexFilterPredicate = new ComplexFilterPredicate();
        complexFilterPredicate.setOperation(complexOperation);
        complexFilterPredicate.setPredicates(List.of(filterPredicate, filterPredicate2));
        return complexFilterPredicate;
    }

    private static EdgeQueryFilter getComplexComplexDeviceNameFilter(StringOperation operation, String predicateValue, ComplexOperation complexOperation, StringOperation operation2, String predicateValue2) {
        ComplexFilterPredicate complexFilterPredicate = getComplexStringFilterPredicate(operation, predicateValue, complexOperation, operation2, predicateValue2);
        DataKey key = new DataKey(EntityKeyType.ENTITY_FIELD, "name", 3);
        return new EdgeQueryFilter(key, EntityKeyValueType.STRING, complexFilterPredicate);
    }

    private static EdgeQueryFilter getComplexComplexDeviceNameFilter(StringOperation operation, String predicateValue, ComplexOperation complexOperation, StringOperation operation2, String predicateValue2,
                                                                ComplexOperation complexOperation2, StringOperation operation3, String predicateValue3) {
        ComplexFilterPredicate complexFilterPredicate = getComplexStringFilterPredicate(operation, predicateValue, complexOperation, operation2, predicateValue2);

        StringFilterPredicate filterPredicate = new StringFilterPredicate();
        filterPredicate.setOperation(operation3);
        filterPredicate.setValue(FilterPredicateValue.fromString(predicateValue3));

        ComplexFilterPredicate mainComplexFilterPredicate = new ComplexFilterPredicate();
        mainComplexFilterPredicate.setOperation(complexOperation2);
        mainComplexFilterPredicate.setPredicates(List.of(complexFilterPredicate, filterPredicate));

        DataKey key = new DataKey(EntityKeyType.ENTITY_FIELD, "name", 3);
        return new EdgeQueryFilter(key, EntityKeyValueType.STRING, mainComplexFilterPredicate);
    }

    private static ComplexFilterPredicate getComplexStringFilterPredicate(StringOperation operation, String predicateValue, ComplexOperation complexOperation, StringOperation operation2, String predicateValue2) {
        StringFilterPredicate filterPredicate = new StringFilterPredicate();
        filterPredicate.setOperation(operation);
        filterPredicate.setValue(FilterPredicateValue.fromString(predicateValue));

        StringFilterPredicate filterPredicate2 = new StringFilterPredicate();
        filterPredicate2.setOperation(operation2);
        filterPredicate2.setValue(FilterPredicateValue.fromString(predicateValue2));

        ComplexFilterPredicate complexFilterPredicate = new ComplexFilterPredicate();
        complexFilterPredicate.setOperation(complexOperation);
        complexFilterPredicate.setPredicates(List.of(filterPredicate, filterPredicate2));
        return complexFilterPredicate;
    }

    // --- OR operation tests for checkKeyFilters ---

    @Test
    public void testCheckKeyFiltersWithOrOperation() {
        // Entity with temperature=60; filters: temperature>50 (match) and humidity>80 (no data)
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("orDevice1").build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 60.0));

        EdgeQueryFilter tempGt50 = getTemperatureFilter(NumericOperation.GREATER, 50);
        EdgeQueryFilter humidityGt80 = getHumidityFilter(NumericOperation.GREATER, 80);

        // OR: temperature>50 matches, short-circuits to true
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, humidityGt80), ComplexOperation.OR)).isTrue();
    }

    @Test
    public void testCheckKeyFiltersWithOrOperationNoMatch() {
        // Entity with temperature=30; filters: temperature>50 (no match) and temperature<10 (no match)
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("orDevice2").build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 30.0));

        EdgeQueryFilter tempGt50 = getTemperatureFilter(NumericOperation.GREATER, 50);
        EdgeQueryFilter tempLt10 = getTemperatureFilter(NumericOperation.LESS, 10);

        // OR: neither filter matches
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, tempLt10), ComplexOperation.OR)).isFalse();
    }

    @Test
    public void testCheckKeyFiltersWithOrOperationSameKey() {
        // Entity with temperature=5; filters: temperature>50 (no match) and temperature<10 (match)
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("orDevice3").build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 5.0));

        EdgeQueryFilter tempGt50 = getTemperatureFilter(NumericOperation.GREATER, 50);
        EdgeQueryFilter tempLt10 = getTemperatureFilter(NumericOperation.LESS, 10);

        // OR on same key: second filter matches
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, tempLt10), ComplexOperation.OR)).isTrue();
    }

    @Test
    public void testCheckKeyFiltersWithAndOperationUnchanged() {
        // Entity with temperature=60 and humidity=90
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("andDevice1").build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 60.0));
        deviceData.putTs(6, new LongDataPoint(System.currentTimeMillis(), 90));

        EdgeQueryFilter tempGt50 = getTemperatureFilter(NumericOperation.GREATER, 50);
        EdgeQueryFilter humidityGt80 = getHumidityFilter(NumericOperation.GREATER, 80);

        // AND: both match
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, humidityGt80), ComplexOperation.AND)).isTrue();

        // Now with humidity=70 -- humidity>80 fails
        DeviceData deviceData2 = new DeviceData(UUID.randomUUID());
        deviceData2.setCustomerId(UUID.randomUUID());
        deviceData2.setFields(DeviceFields.builder().name("andDevice2").build());
        deviceData2.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 60.0));
        deviceData2.putTs(6, new LongDataPoint(System.currentTimeMillis(), 70));

        // AND: humidity>80 fails
        assertThat(RepositoryUtils.checkKeyFilters(deviceData2, List.of(tempGt50, humidityGt80), ComplexOperation.AND)).isFalse();
    }

    @Test
    public void testCheckKeyFiltersWithNullOperationDefaultsToAnd() {
        // Entity with temperature=60 and humidity=90
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("nullOpDevice").build());
        deviceData.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 60.0));
        deviceData.putTs(6, new LongDataPoint(System.currentTimeMillis(), 90));

        EdgeQueryFilter tempGt50 = getTemperatureFilter(NumericOperation.GREATER, 50);
        EdgeQueryFilter humidityGt80 = getHumidityFilter(NumericOperation.GREATER, 80);

        // null operation should behave like AND
        boolean nullResult = RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, humidityGt80), null);
        boolean andResult = RepositoryUtils.checkKeyFilters(deviceData, List.of(tempGt50, humidityGt80), ComplexOperation.AND);
        assertThat(nullResult).isEqualTo(andResult);
        assertThat(nullResult).isTrue();

        // Entity with temperature=60 and humidity=70 -- humidity>80 fails
        DeviceData deviceData2 = new DeviceData(UUID.randomUUID());
        deviceData2.setCustomerId(UUID.randomUUID());
        deviceData2.setFields(DeviceFields.builder().name("nullOpDevice2").build());
        deviceData2.putTs(5, new DoubleDataPoint(System.currentTimeMillis(), 60.0));
        deviceData2.putTs(6, new LongDataPoint(System.currentTimeMillis(), 70));

        boolean nullResult2 = RepositoryUtils.checkKeyFilters(deviceData2, List.of(tempGt50, humidityGt80), null);
        boolean andResult2 = RepositoryUtils.checkKeyFilters(deviceData2, List.of(tempGt50, humidityGt80), ComplexOperation.AND);
        assertThat(nullResult2).isEqualTo(andResult2);
        assertThat(nullResult2).isFalse();
    }

    @Test
    public void testCheckKeyFiltersWithOrEmptyFilters() {
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("emptyFilterDevice").build());

        // OR with empty filters = include all (matches SQL behavior)
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, Collections.emptyList(), ComplexOperation.OR)).isTrue();
    }

    @Test
    public void testCheckKeyFiltersWithOrStringEntityFieldFilters() {
        // Entity with name="loranet device 123"
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name("loranet device 123").build());

        // Filter 1: name STARTS_WITH "mqtt" (no match)
        EdgeQueryFilter nameStartsMqtt = getStringEntityFieldFilter("name", StringOperation.STARTS_WITH, "mqtt");
        // Filter 2: name CONTAINS "lora" (match)
        EdgeQueryFilter nameContainsLora = getStringEntityFieldFilter("name", StringOperation.CONTAINS, "lora");

        // OR: second filter matches
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(nameStartsMqtt, nameContainsLora), ComplexOperation.OR)).isTrue();

        // AND: first filter fails
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(nameStartsMqtt, nameContainsLora), ComplexOperation.AND)).isFalse();
    }

    @Test
    public void testCheckKeyFiltersWithOrEntityFieldNullStringSpecialCase() {
        // Entity with name=null — tests the special case where null string + entity field = match
        DeviceData deviceData = new DeviceData(UUID.randomUUID());
        deviceData.setCustomerId(UUID.randomUUID());
        deviceData.setFields(DeviceFields.builder().name(null).build());

        // Filter on entity field "label" which is not set (null)
        EdgeQueryFilter labelFilter = getStringEntityFieldFilter("label", StringOperation.STARTS_WITH, "test");
        // Filter on timeseries (non-entity-field) that doesn't exist
        EdgeQueryFilter tempFilter = getTemperatureFilter(NumericOperation.GREATER, 50);

        // Entity field with null string = match (special case in evaluateSingleFilter)
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(labelFilter), ComplexOperation.OR)).isTrue();
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(labelFilter), ComplexOperation.AND)).isTrue();

        // Non-entity-field with missing data = no match
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(tempFilter), ComplexOperation.OR)).isFalse();

        // OR: entity field null match + missing timeseries = true (first matches)
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(labelFilter, tempFilter), ComplexOperation.OR)).isTrue();

        // AND: entity field null match + missing timeseries = false (second fails)
        assertThat(RepositoryUtils.checkKeyFilters(deviceData, List.of(labelFilter, tempFilter), ComplexOperation.AND)).isFalse();
    }

}
