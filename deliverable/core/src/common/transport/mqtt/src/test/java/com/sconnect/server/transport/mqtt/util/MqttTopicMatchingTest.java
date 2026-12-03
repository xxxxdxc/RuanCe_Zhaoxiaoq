// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.transport.mqtt.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.sconnect.server.common.data.device.profile.MqttTopics;
import com.sconnect.server.transport.mqtt.session.MqttTopicMatcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The MQTT transport decides what an incoming message means from its topic, so the topic
 * filters are part of the inter-system contract: a device publishes to
 * {@code v1/devices/me/telemetry} and expects the platform to store the payload, and a
 * profile-level filter such as {@code sensors/+/temperature} has to accept exactly the
 * topics the operator meant.
 *
 * <p>Nothing here needs a broker: the filters are pure string matchers.
 */
class MqttTopicMatchingTest {

    @Test
    void anExactFilterAcceptsOnlyThatTopic() {
        MqttTopicFilter filter = MqttTopicFilterFactory.toFilter(MqttTopics.DEVICE_TELEMETRY_TOPIC);

        assertThat(filter.filter("v1/devices/me/telemetry")).isTrue();
        assertThat(filter.filter("v1/devices/me/attributes")).isFalse();
        assertThat(filter.filter("v1/devices/me/telemetry/extra")).isFalse();
    }

    @Test
    void aSingleLevelWildcardMatchesOneSegment() {
        MqttTopicFilter filter = MqttTopicFilterFactory.toFilter("v1/devices/+/telemetry");

        assertThat(filter.filter("v1/devices/abc/telemetry")).isTrue();
        // `+` is one level, never two.
        assertThat(filter.filter("v1/devices/abc/def/telemetry")).isFalse();
        assertThat(filter.filter("v1/devices//telemetry")).isFalse();
    }

    @Test
    void aMultiLevelWildcardMatchesTheRestOfTheTopic() {
        MqttTopicFilter filter = MqttTopicFilterFactory.toFilter("v1/devices/#");

        assertThat(filter.filter("v1/devices")).isTrue();
        assertThat(filter.filter("v1/devices/me")).isTrue();
        assertThat(filter.filter("v1/devices/me/telemetry/extra")).isTrue();
        assertThat(filter.filter("v1/gateways")).isFalse();
    }

    @Test
    void theBareMultiLevelWildcardAcceptsEverything() {
        MqttTopicFilter filter = MqttTopicFilterFactory.toFilter("#");

        assertThat(filter).isInstanceOf(AlwaysTrueTopicFilter.class);
        assertThat(filter.filter("anything/at/all")).isTrue();
        assertThat(filter.filter("")).isTrue();
    }

    @Test
    void anEmptyFilterIsRejectedInsteadOfMatchingEverything() {
        assertThatThrownBy(() -> MqttTopicFilterFactory.toFilter(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MqttTopicFilterFactory.toFilter(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theDefaultFiltersFollowTheDeviceApiTopics() {
        assertThat(MqttTopicFilterFactory.getDefaultTelemetryFilter().filter(MqttTopics.DEVICE_TELEMETRY_TOPIC))
                .isTrue();
        assertThat(MqttTopicFilterFactory.getDefaultAttributesFilter().filter(MqttTopics.DEVICE_ATTRIBUTES_TOPIC))
                .isTrue();
        // The default filters are the two device topics and nothing else, so a profile that
        // leaves them alone does not silently accept an unrelated topic.
        assertThat(MqttTopicFilterFactory.getDefaultTelemetryFilter().filter("some/other/topic")).isFalse();
    }

    /**
     * A device publishes a request and subscribes to the response; the platform answers on
     * {@code .../response/<id>}. The two must stay distinct, or the platform would read its
     * own answer as a new request.
     */
    @ParameterizedTest(name = "{0} is not its own response topic")
    @ValueSource(strings = {
            MqttTopics.DEVICE_ATTRIBUTES_REQUEST_TOPIC_PREFIX,
            MqttTopics.DEVICE_RPC_REQUESTS_TOPIC,
            MqttTopics.GATEWAY_ATTRIBUTES_REQUEST_TOPIC})
    void requestTopicsAreDistinctFromResponses(String requestTopic) {
        assertThat(requestTopic).isNotBlank().doesNotContain("+");
        assertThat(requestTopic).doesNotContain("response");
    }

    @Test
    void theDeviceAndGatewayApisLiveUnderDifferentPrefixes() {
        assertThat(MqttTopics.DEVICE_TELEMETRY_TOPIC).startsWith("v1/devices/me");
        assertThat(MqttTopics.GATEWAY_TELEMETRY_TOPIC).startsWith("v1/gateway");
        assertThat(MqttTopics.GATEWAY_TELEMETRY_TOPIC).isNotEqualTo(MqttTopics.DEVICE_TELEMETRY_TOPIC);
    }

    /**
     * Subscription matching inside the transport uses {@link MqttTopicMatcher}, which has its
     * own wildcard rules; a mismatch there means a subscribed device never receives its own
     * response.
     */
    @Test
    void theSessionMatcherTreatsPlusAsOneLevel() {
        MqttTopicMatcher matcher = new MqttTopicMatcher("v1/devices/me/rpc/request/+");

        assertThat(matcher.matches("v1/devices/me/rpc/request/1")).isTrue();
        assertThat(matcher.matches("v1/devices/me/rpc/request/1/2")).isFalse();
        assertThat(matcher.matches("v1/devices/me/rpc/request")).isFalse();
    }

}
