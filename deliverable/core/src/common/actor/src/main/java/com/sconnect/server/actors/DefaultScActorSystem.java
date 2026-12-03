// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors;

import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.common.msg.ScActorMsg;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Slf4j
@Data
public class DefaultScActorSystem implements ScActorSystem {

    private final ConcurrentMap<String, Dispatcher> dispatchers = new ConcurrentHashMap<>();
    private final ConcurrentMap<ScActorId, ScActorMailbox> actors = new ConcurrentHashMap<>();
    private final ConcurrentMap<ScActorId, ReentrantLock> actorCreationLocks = new ConcurrentHashMap<>();
    private final ConcurrentMap<ScActorId, Set<ScActorId>> parentChildMap = new ConcurrentHashMap<>();

    @Getter
    private final ScActorSystemSettings settings;
    @Getter
    private final ScheduledExecutorService scheduler;

    public DefaultScActorSystem(ScActorSystemSettings settings) {
        this.settings = settings;
        this.scheduler = SconnectExecutors.newScheduledThreadPool(settings.getSchedulerPoolSize(), "actor-system-scheduler");
    }

    @Override
    public void createDispatcher(String dispatcherId, ExecutorService executor) {
        Dispatcher current = dispatchers.putIfAbsent(dispatcherId, new Dispatcher(dispatcherId, executor));
        if (current != null) {
            throw new RuntimeException("Dispatcher with id [" + dispatcherId + "] is already registered!");
        }
    }

    @Override
    public void destroyDispatcher(String dispatcherId) {
        Dispatcher dispatcher = dispatchers.remove(dispatcherId);
        if (dispatcher != null) {
            dispatcher.getExecutor().shutdownNow();
        } else {
            throw new RuntimeException("Dispatcher with id [" + dispatcherId + "] is not registered!");
        }
    }

    @Override
    public ScActorRef getActor(ScActorId actorId) {
        return actors.get(actorId);
    }

    @Override
    public ScActorRef createRootActor(String dispatcherId, ScActorCreator creator) {
        return createActor(dispatcherId, creator, null);
    }

    @Override
    public ScActorRef createChildActor(String dispatcherId, ScActorCreator creator, ScActorId parent) {
        return createActor(dispatcherId, creator, parent);
    }

    private ScActorRef createActor(String dispatcherId, ScActorCreator creator, ScActorId parent) {
        Dispatcher dispatcher = dispatchers.get(dispatcherId);
        if (dispatcher == null) {
            log.warn("Dispatcher with id [{}] is not registered!", dispatcherId);
            throw new RuntimeException("Dispatcher with id [" + dispatcherId + "] is not registered!");
        }

        ScActorId actorId = creator.createActorId();
        ScActorMailbox actorMailbox = actors.get(actorId);
        if (actorMailbox != null) {
            log.debug("Actor with id [{}] is already registered!", actorId);
        } else {
            Lock actorCreationLock = actorCreationLocks.computeIfAbsent(actorId, id -> new ReentrantLock());
            actorCreationLock.lock();
            try {
                actorMailbox = actors.get(actorId);
                if (actorMailbox == null) {
                    log.debug("Creating actor with id [{}]!", actorId);
                    ScActor actor = creator.createActor();
                    ScActorRef parentRef = null;
                    if (parent != null) {
                        parentRef = getActor(parent);
                        if (parentRef == null) {
                            throw new ScActorNotRegisteredException(parent, "Parent Actor with id [" + parent + "] is not registered!");
                        }
                    }
                    ScActorMailbox mailbox = new ScActorMailbox(this, settings, actorId, parentRef, actor, dispatcher);
                    actors.put(actorId, mailbox);
                    mailbox.initActor();
                    actorMailbox = mailbox;
                    if (parent != null) {
                        parentChildMap.computeIfAbsent(parent, id -> ConcurrentHashMap.newKeySet()).add(actorId);
                    }
                } else {
                    log.debug("Actor with id [{}] is already registered!", actorId);
                }
            } finally {
                actorCreationLock.unlock();
                actorCreationLocks.remove(actorId);
            }
        }
        return actorMailbox;
    }

    @Override
    public void tellWithHighPriority(ScActorId target, ScActorMsg actorMsg) {
        tell(target, actorMsg, true);
    }

    @Override
    public void tell(ScActorId target, ScActorMsg actorMsg) {
        tell(target, actorMsg, false);
    }

    private void tell(ScActorId target, ScActorMsg actorMsg, boolean highPriority) {
        ScActorMailbox mailbox = actors.get(target);
        if (mailbox == null) {
            throw new ScActorNotRegisteredException(target, "Actor with id [" + target + "] is not registered!");
        }
        if (highPriority) {
            mailbox.tellWithHighPriority(actorMsg);
        } else {
            mailbox.tell(actorMsg);
        }
    }


    @Override
    public void broadcastToChildren(ScActorId parent, ScActorMsg msg) {
        broadcastToChildren(parent, msg, false);
    }

    @Override
    public void broadcastToChildren(ScActorId parent, ScActorMsg msg, boolean highPriority) {
        broadcastToChildren(parent, id -> true, msg, highPriority);
    }

    @Override
    public void broadcastToChildren(ScActorId parent, Predicate<ScActorId> childFilter, ScActorMsg msg) {
        broadcastToChildren(parent, childFilter, msg, false);
    }

    @Override
    public void broadcastToChildren(ScActorId parent, Predicate<ScActorId> childFilter, ScActorMsg msg, boolean highPriority) {
        Set<ScActorId> children = parentChildMap.get(parent);
        if (children != null) {
            children.stream().filter(childFilter).forEach(id -> {
                try {
                    tell(id, msg, highPriority);
                } catch (ScActorNotRegisteredException e) {
                    log.warn("Actor is missing for {}", id);
                }
            });
        }
    }

    @Override
    public List<ScActorId> filterChildren(ScActorId parent, Predicate<ScActorId> childFilter) {
        Set<ScActorId> children = parentChildMap.get(parent);
        if (children != null) {
            return children.stream().filter(childFilter).collect(Collectors.toList());
        } else {
            return Collections.emptyList();
        }
    }

    @Override
    public void stop(ScActorRef actorRef) {
        stop(actorRef.getActorId());
    }

    @Override
    public void stop(ScActorId actorId) {
        Set<ScActorId> children = parentChildMap.remove(actorId);
        if (children != null) {
            for (ScActorId child : children) {
                stop(child);
            }
        }
        parentChildMap.values().forEach(parentChildren -> parentChildren.remove(actorId));

        ScActorMailbox mailbox = actors.remove(actorId);
        if (mailbox != null) {
            mailbox.destroy(null);
        }
    }

    @Override
    public void stop() {
        dispatchers.values().forEach(dispatcher -> {
            dispatcher.getExecutor().shutdown();
            try {
                dispatcher.getExecutor().awaitTermination(3, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                log.warn("[{}] Failed to stop dispatcher", dispatcher.getDispatcherId(), e);
            }
        });
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        actors.clear();
    }

}
