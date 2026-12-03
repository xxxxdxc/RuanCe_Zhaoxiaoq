// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.activity.strategy;

public interface ActivityStrategy {

    boolean onActivity();

    boolean onReportingPeriodEnd();

}
