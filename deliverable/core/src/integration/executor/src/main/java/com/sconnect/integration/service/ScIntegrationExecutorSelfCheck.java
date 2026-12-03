// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service;

import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.script.api.js.JsInvokeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Prints what this executor can actually do.
 *
 * <p>The integration host is the part of the topology that was rebuilt from
 * scratch, so the facts worth logging at startup are: which service it registered
 * as, how many integration types exist, and which JS engine will run the
 * converters. When a converter fails because of a missing engine capability, these
 * lines say whether the engine was even loaded.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScIntegrationExecutorSelfCheck implements ApplicationRunner {

    private final ApplicationContext applicationContext;
    private final ObjectProvider<JsInvokeService> jsInvokeService;

    @Value("${service.type:sc-integration-executor}")
    private String serviceType;

    @Override
    public void run(ApplicationArguments args) {
        JsInvokeService engine = jsInvokeService.getIfAvailable();
        // The enum lists every type the platform knows; the ones this executor can
        // actually run are the ones it reports to the core over ZooKeeper, and that
        // set is smaller because some libraries are not on the classpath.
        log.info("[self-check] service.type={} ({}) integrationTypeEnums={} jsEngine={} beans={}",
                serviceType,
                ServiceType.of(serviceType),
                IntegrationType.values().length,
                engine == null ? "none" : engine.getClass().getSimpleName(),
                applicationContext.getBeanDefinitionCount());
    }

}
