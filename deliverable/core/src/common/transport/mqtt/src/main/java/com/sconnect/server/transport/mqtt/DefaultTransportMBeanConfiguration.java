// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.mqtt;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jmx.export.MBeanExporter;
import com.sconnect.server.common.transport.service.DefaultTransportService;
import com.sconnect.server.queue.util.ScTransportComponent;

import java.util.HashMap;
import java.util.Map;

@Configuration
@ScTransportComponent
@RequiredArgsConstructor
public class DefaultTransportMBeanConfiguration {

    private final DefaultTransportService transportService;

    @Bean
    public HashMapObserver hashMapObserver() {
        return new HashMapObserver(transportService.sessions);
    }

    @Bean
    public MBeanExporter mBeanExporter() {
        MBeanExporter exporter = new MBeanExporter();
        Map<String, Object> beans = new HashMap<>();
        beans.put("com.sconnect:type=TransportSessionMapObserver", hashMapObserver());
        exporter.setBeans(beans);
        return exporter;
    }

}
