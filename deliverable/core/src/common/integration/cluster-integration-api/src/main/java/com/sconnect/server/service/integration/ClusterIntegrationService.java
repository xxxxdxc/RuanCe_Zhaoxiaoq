// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import org.springframework.context.ApplicationListener;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;

public interface ClusterIntegrationService extends ApplicationListener<PartitionChangeEvent> {

}
