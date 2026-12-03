// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.trendz;

import java.io.Serializable;

public record TrendzConfiguration(String trendzUrl, String scUrl) implements Serializable {}
