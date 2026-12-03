// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue;

import org.springframework.context.ApplicationListener;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;

public interface ScCalculatedFieldConsumerService extends ApplicationListener<PartitionChangeEvent> {

}
