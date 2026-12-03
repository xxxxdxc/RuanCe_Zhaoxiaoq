// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol;

import org.springframework.context.ApplicationListener;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;

public interface ClusterVersionControlService extends ApplicationListener<PartitionChangeEvent> {
}
