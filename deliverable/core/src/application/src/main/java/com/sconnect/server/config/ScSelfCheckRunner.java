// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.config;

import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScServiceTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Prints the contract the process started with.
 *
 * <p>Most of the defects of this rewrite were silent: a bean gated on a
 * {@code service.type} value that no process could satisfy simply did not load,
 * and nothing said so. These four lines make the load-bearing configuration
 * visible in the log, so a missing piece can be recognised from the startup output
 * instead of from the first request that needs it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScSelfCheckRunner implements ApplicationRunner {

    private final ApplicationContext applicationContext;

    @Value("${service.type:monolith}")
    private String serviceType;

    @Override
    public void run(ApplicationArguments args) {
        ServiceType resolved = ServiceType.of(serviceType);
        // Actuator registers a second RequestMappingHandlerMapping, so the web
        // mapping has to be taken by name.
        int endpoints = -1;
        try {
            endpoints = applicationContext
                    .getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class)
                    .getHandlerMethods()
                    .size();
        } catch (Exception e) {
            log.debug("REST endpoint count is not available", e);
        }
        int beans = applicationContext.getBeanDefinitionCount();
        log.info("[self-check] service.type={} ({}, mono={}) beans={} restEndpoints={}",
                serviceType,
                resolved,
                ScServiceTypes.MONOLITH.equals(serviceType),
                beans,
                endpoints);
    }

}
