// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.transport.lwm2m.server.store;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.leshan.core.SecurityMode;
import org.eclipse.leshan.core.peer.OscoreIdentity;
import org.eclipse.leshan.server.security.NonUniqueSecurityInfoException;
import org.eclipse.leshan.server.security.SecurityInfo;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.integration.redis.util.RedisLockRegistry;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.transport.lwm2m.secure.ScLwM2MSecurityInfo;

import java.util.concurrent.locks.Lock;

import static com.sconnect.server.transport.lwm2m.server.store.ScLwM2mRedisRegistrationStore.REG_EP;

@Slf4j
public class ScLwM2mRedisSecurityStore implements ScEditableSecurityStore {
    private static final String SEC_EP = "SEC#EP#";
    private static final String LOCK_EP = "LOCK#EP#";
    private static final String PSKID_SEC = "PSKID#SEC";

    private final RedisConnectionFactory connectionFactory;
    private final RedisLockRegistry redisLock;

    public ScLwM2mRedisSecurityStore(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
        redisLock = new RedisLockRegistry(connectionFactory, "Security");
    }

    @Override
    public SecurityInfo getByEndpoint(String endpoint) {
        Lock lock = null;
        try (var connection = connectionFactory.getConnection()) {
            lock = redisLock.obtain(toLockKey(endpoint));
            lock.lock();
            byte[] data = connection.stringCommands().get((SEC_EP + endpoint).getBytes());
            if (data == null || data.length == 0) {
                return null;
            } else {
                ScLwM2MSecurityInfo scLwM2MSecurityInfo = JavaSerDesUtil.decode(data);
                if (scLwM2MSecurityInfo != null) {
                    if (SecurityMode.NO_SEC.equals(scLwM2MSecurityInfo.getSecurityMode())){
                        return SecurityInfo.newPreSharedKeyInfo(SecurityMode.NO_SEC.toString(), SecurityMode.NO_SEC.toString(),
                                SecurityMode.NO_SEC.toString().getBytes());
                    } else {
                        return scLwM2MSecurityInfo.getSecurityInfo();
                    }
                } else if (SecurityMode.NO_SEC.equals(getSecurityModeByRegistration (connection,  endpoint))){

                    // for tests: redis connect NoSec (securityInfo == null)
                    log.info("lwm2m redis securityStore (decode - bad, registration - unsecure). Endpoint: [{}], secMode: [NoSec] key: [{}], data [{}]", endpoint, SEC_EP, data);

                    return SecurityInfo.newPreSharedKeyInfo(SecurityMode.NO_SEC.toString(), SecurityMode.NO_SEC.toString(),
                            SecurityMode.NO_SEC.toString().getBytes());
                } else {

                    // for tests: redis connect NoSec (securityInfo == null)
                    log.info("lwm2m redis securityStore (decode - bad, registration is not unsecure) - return null. Endpoint: [{}], key: [{}], data [{}]", endpoint, SEC_EP, data);

                    return null;
                }
            }
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    @Override
    public SecurityInfo getByIdentity(String identity) {
        Lock lock = null;
        try (var connection = connectionFactory.getConnection()) {
            lock = redisLock.obtain(toLockKey(identity));
            lock.lock();
            byte[] ep = connection.hashCommands().hGet(PSKID_SEC.getBytes(), identity.getBytes());
            if (ep == null) {
                return null;
            } else {
                byte[] data = connection.stringCommands().get((SEC_EP + new String(ep)).getBytes());
                if (data == null || data.length == 0) {
                    return null;
                } else {
                    return ((ScLwM2MSecurityInfo) JavaSerDesUtil.decode(data)).getSecurityInfo();
                }
            }
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    @Override
    public SecurityInfo getByOscoreIdentity(OscoreIdentity oscoreIdentity) {
        return null;
    }

    @Override
    public void put(ScLwM2MSecurityInfo scSecurityInfo) throws NonUniqueSecurityInfoException {
        SecurityInfo info = scSecurityInfo.getSecurityInfo();
        byte[] scSecurityInfoSerialized = JavaSerDesUtil.encode(scSecurityInfo);
        Lock lock = null;
        try (var connection = connectionFactory.getConnection()) {
            lock = redisLock.obtain(scSecurityInfo.getEndpoint());
            lock.lock();
            if (info != null && info.getPskIdentity() != null) {
                byte[] oldEndpointBytes = connection.hashCommands().hGet(PSKID_SEC.getBytes(), info.getPskIdentity().getBytes());
                if (oldEndpointBytes != null) {
                    String oldEndpoint = new String(oldEndpointBytes);
                    if (!oldEndpoint.equals(info.getEndpoint())) {
                        throw new NonUniqueSecurityInfoException("PSK Identity " + info.getPskIdentity() + " is already used");
                    }
                    connection.hashCommands().hSet(PSKID_SEC.getBytes(), info.getPskIdentity().getBytes(), info.getEndpoint().getBytes());
                }
            }

            byte[] previousData = connection.stringCommands().getSet((SEC_EP + scSecurityInfo.getEndpoint()).getBytes(), scSecurityInfoSerialized);

                // for tests: redis connect NoSec (securityInfo == null)
            log.info("lwm2m redis connect. Endpoint: [{}], secMode: [{}] key: [{}], scSecurityInfoSerialized [{}]",
                    scSecurityInfo.getEndpoint(), scSecurityInfo.getSecurityMode().name(), SEC_EP, scSecurityInfoSerialized);

            if (previousData != null && info != null) {
                String previousIdentity = ((ScLwM2MSecurityInfo) JavaSerDesUtil.decode(previousData)).getSecurityInfo().getPskIdentity();
                if (previousIdentity != null && !previousIdentity.equals(info.getPskIdentity())) {
                    connection.hashCommands().hDel(PSKID_SEC.getBytes(), previousIdentity.getBytes());
                }
            }
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    @Override
    public ScLwM2MSecurityInfo getScLwM2MSecurityInfoByEndpoint(String endpoint) {
        Lock lock = null;
        try (var connection = connectionFactory.getConnection()) {
            lock = redisLock.obtain(endpoint);
            lock.lock();
            byte[] data = connection.stringCommands().get((SEC_EP + endpoint).getBytes());
            if (data != null && data.length > 0) {
                return JavaSerDesUtil.decode(data);
            } else {
                return null;
            }
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    @Override
    public void remove(String endpoint) {
        Lock lock = null;
        try (var connection = connectionFactory.getConnection()) {
            lock = redisLock.obtain(endpoint);
            lock.lock();
            byte[] data = connection.stringCommands().get((SEC_EP + endpoint).getBytes());
            if (data != null && data.length > 0) {
                SecurityInfo info = ((ScLwM2MSecurityInfo) JavaSerDesUtil.decode(data)).getSecurityInfo();
                if (info != null && info.getPskIdentity() != null) {
                    connection.hashCommands().hDel(PSKID_SEC.getBytes(), info.getPskIdentity().getBytes());
                }
                connection.keyCommands().del((SEC_EP + endpoint).getBytes());
            }
        } finally {
            if (lock != null) {
                lock.unlock();
            }
        }
    }

    private String toLockKey(String endpoint) {
        return LOCK_EP + endpoint;
    }

    private SecurityMode getSecurityModeByRegistration (RedisConnection connection, String endpoint) {
        try {
            byte[] data = connection.stringCommands().get((REG_EP + endpoint).getBytes());
            JsonNode registrationNode = JacksonUtil.fromString(new String(data != null ? data : new byte[0]), JsonNode.class);
            String typeModeStr = registrationNode.get("transportdata").get("identity").get("type").asText();
            return "unsecure".equals(typeModeStr) ? SecurityMode.NO_SEC : null;
        } catch (Exception e) {
            log.error("Redis: Failed get SecurityMode by Registration, endpoint: [{}]", endpoint, e);
            return null;
        }

    }
}
