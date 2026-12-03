// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.common.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScVersionUtilsTest {

    @Test
    void compareEqualVersions() {
        assertThat(ScVersionUtils.compare("3.6.0", "3.6.0")).isZero();
    }

    @Test
    void compareTreatsMissingTrailingComponentsAsZero() {
        assertThat(ScVersionUtils.compare("3.6", "3.6.0")).isZero();
        assertThat(ScVersionUtils.compare("3.6.0", "3.6")).isZero();
    }

    @Test
    void compareOrdersByComponentNotLexically() {
        assertThat(ScVersionUtils.compare("3.6.1", "3.6.0")).isPositive();
        assertThat(ScVersionUtils.compare("3.6.0", "3.6.1")).isNegative();
        assertThat(ScVersionUtils.compare("3.10.0", "3.9.0")).isPositive();
    }

    @Test
    void compareTreatsNullAndEmptyAsLowest() {
        assertThat(ScVersionUtils.compare(null, "0.0.0")).isZero();
        assertThat(ScVersionUtils.compare("", "0")).isZero();
        assertThat(ScVersionUtils.compare(null, "1.0.0")).isNegative();
        assertThat(ScVersionUtils.compare("1.0.0", null)).isPositive();
    }

    @Test
    void compareToleratesNonNumericComponents() {
        assertThat(ScVersionUtils.compare("latest", "0")).isZero();
        assertThat(ScVersionUtils.compare("stable", "1.0.0")).isNegative();
        assertThat(ScVersionUtils.compare("3.8-stable", "3.7.0")).isPositive();
        assertThat(ScVersionUtils.compare("1.0.0PE", "1.0.0")).isZero();
        assertThat(ScVersionUtils.compare("latest-arm64", "latest")).isZero();
    }

    @Test
    void extractStartingDigitsStripsSuffix() {
        assertThat(ScVersionUtils.extractStartingDigits("4.3.1.1PE-SNAPSHOT")).isEqualTo("4.3.1.1");
        assertThat(ScVersionUtils.extractStartingDigits("4.3.1.2EDGEPE")).isEqualTo("4.3.1.2");
        assertThat(ScVersionUtils.extractStartingDigits("3.8-stable")).isEqualTo("3.8");
    }

    @Test
    void extractStartingDigitsHandlesNullAndPlainVersion() {
        assertThat(ScVersionUtils.extractStartingDigits(null)).isEmpty();
        assertThat(ScVersionUtils.extractStartingDigits("4.3.1")).isEqualTo("4.3.1");
    }
}
