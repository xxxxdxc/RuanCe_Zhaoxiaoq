// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.transport.lwm2m.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LwM2M addresses a resource with a path such as {@code /3/0/1} and, when several versions
 * of an object are registered, {@code /3_1.0/0/1}. The transport stores that path as the
 * key of the telemetry it receives, so the conversions below are part of the inter-system
 * contract: get them wrong and a value lands under an object version that no profile
 * references.
 *
 * <p>The conversions are pure string operations and run without a LwM2M server.
 */
class LwM2MTopicParsingTest {

    @Test
    void aVersionedObjectIdLosesItsVersion() {
        assertThat(LwM2MTransportUtil.fromVersionedIdToObjectId("/3_1.0/0/1")).isEqualTo("/3/0/1");
        assertThat(LwM2MTransportUtil.fromVersionedIdToObjectId("/3_1.1/0/1")).isEqualTo("/3/0/1");
    }

    @Test
    void anUnversionedIdIsReturnedAsIs() {
        assertThat(LwM2MTransportUtil.fromVersionedIdToObjectId("/3/0/1")).isEqualTo("/3/0/1");
        assertThat(LwM2MTransportUtil.fromVersionedIdToObjectId("/1/0")).isEqualTo("/1/0");
        assertThat(LwM2MTransportUtil.fromVersionedIdToObjectId(null)).isNull();
    }

    @Test
    void theVersionIsReadFromAVersionedIdAndDefaultsOtherwise() {
        assertThat(LwM2MTransportUtil.getVerFromPathIdVerOrId("/3_1.0/0/1")).isEqualTo("1.0");
        assertThat(LwM2MTransportUtil.getVerFromPathIdVerOrId("/3_1.1/0/1")).isEqualTo("1.1");
        assertThat(LwM2MTransportUtil.getVerFromPathIdVerOrId("/3/0/1"))
                .isEqualTo(LwM2MTransportUtil.LWM2M_OBJECT_VERSION_DEFAULT);
    }

    /**
     * A path that carries no version falls back to the default instead of failing, and a
     * string that is not a path at all answers null rather than throwing while the platform
     * reads a device's registration.
     */
    @Test
    void aPathWithoutAVersionFallsBackToTheDefault() {
        assertThat(LwM2MTransportUtil.getVerFromPathIdVerOrId("/3"))
                .isEqualTo(LwM2MTransportUtil.LWM2M_OBJECT_VERSION_DEFAULT);
        assertThat(LwM2MTransportUtil.getVerFromPathIdVerOrId("3")).isNull();
    }

    @Test
    void theBootstrapAndRegistrationTriggerPathsAreTheStandardOnes() {
        // These are written into the device's server object; a typo silently stops the
        // device from ever completing its bootstrap.
        assertThat(LwM2MTransportUtil.REGISTRATION_TRIGGER_PARAMS_ID).isEqualTo("/1/0/8");
        assertThat(LwM2MTransportUtil.BOOTSTRAP_TRIGGER_PARAMS_ID).isEqualTo("/1/0/9");
    }

    /**
     * The log scopes are what the platform accepts on the {@code transportLog} path; the
     * console filters by them.
     */
    @Test
    void theLogScopesAreTheDocumentedFour() {
        assertThat(LwM2MTransportUtil.LOG_LWM2M_TELEMETRY).isEqualTo("transportLog");
        assertThat(LwM2MTransportUtil.LOG_LWM2M_INFO).isEqualTo("info");
        assertThat(LwM2MTransportUtil.LOG_LWM2M_WARN).isEqualTo("warn");
        assertThat(LwM2MTransportUtil.LOG_LWM2M_ERROR).isEqualTo("error");
    }

}
