// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.leshan.server.registration.RegistrationStore;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.queue.util.ScLwM2mTransportComponent;
import com.sconnect.server.transport.lwm2m.config.LwM2MTransportServerConfig;
import com.sconnect.server.transport.lwm2m.secure.LwM2mCredentialsSecurityInfoValidator;
import com.sconnect.server.transport.lwm2m.server.LwM2mVersionedModelProvider;

import java.util.Optional;

@Slf4j
@Component
@ScLwM2mTransportComponent
@RequiredArgsConstructor
public class ScLwM2mStoreFactory {

    private final Optional<TBRedisCacheConfiguration> redisConfiguration;
    private final LwM2MTransportServerConfig config;
    private final LwM2mCredentialsSecurityInfoValidator validator;
    private final LwM2mVersionedModelProvider modelProvider;

    @Bean
    private RegistrationStore registrationStore() {
        return redisConfiguration.isPresent() ?
                new ScLwM2mRedisRegistrationStore(config, getConnectionFactory(), modelProvider) :
                new ScInMemoryRegistrationStore(config, config.getCleanPeriodInSec(), modelProvider);
    }

    @Bean
    private ScMainSecurityStore securityStore() {
        return new ScLwM2mSecurityStore(redisConfiguration.isPresent() ?
                new ScLwM2mRedisSecurityStore(getConnectionFactory()) : new ScInMemorySecurityStore(), validator);
    }

    @Bean
    private ScLwM2MClientStore clientStore() {
        return redisConfiguration.isPresent() ? new ScRedisLwM2MClientStore(getConnectionFactory()) : new ScDummyLwM2MClientStore();
    }

    @Bean
    private ScLwM2MModelConfigStore modelConfigStore() {
        return redisConfiguration.isPresent() ? new ScRedisLwM2MModelConfigStore(getConnectionFactory()) : new ScDummyLwM2MModelConfigStore();
    }

    @Bean
    private ScLwM2MClientOtaInfoStore otaStore() {
        return redisConfiguration.isPresent() ? new ScLwM2mRedisClientOtaInfoStore(getConnectionFactory()) : new ScDummyLwM2MClientOtaInfoStore();
    }

    @Bean
    private ScLwM2MDtlsSessionStore sessionStore() {
        return redisConfiguration.isPresent() ? new ScLwM2MDtlsSessionRedisStore(getConnectionFactory()) : new ScL2M2MDtlsSessionInMemoryStore();
    }

    private RedisConnectionFactory getConnectionFactory() {
        return redisConfiguration.get().redisConnectionFactory();
    }

}
