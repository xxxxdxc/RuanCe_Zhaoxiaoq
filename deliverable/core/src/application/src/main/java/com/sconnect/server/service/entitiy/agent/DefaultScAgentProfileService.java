// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.AgentAppProfile;
import com.sconnect.server.common.data.agent.AgentAppProfileRelationInfo;
import com.sconnect.server.common.data.agent.AgentProfile;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.AgentAppProfileId;
import com.sconnect.server.common.data.id.AgentProfileId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.agent.AgentAppProfileService;
import com.sconnect.server.dao.agent.AgentProfileService;
import com.sconnect.server.exception.DataValidationException;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@RequiredArgsConstructor
@ScCoreComponent
@Service
@Slf4j
public class DefaultScAgentProfileService extends AbstractScEntityService implements ScAgentProfileService {

    private final AgentProfileService profileService;
    private final AgentAppProfileService appProfileService;

    @Override
    public AgentProfile save(AgentProfile agentProfile, User user) throws Exception {
        return save(agentProfile, null, user);
    }

    @Transactional
    @Override
    public AgentProfile save(AgentProfile agentProfile, List<AgentAppProfileId> appProfileIds, User user) throws Exception {
        ActionType actionType = agentProfile.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = agentProfile.getTenantId();
        try {
            AgentProfile saved = checkNotNull(profileService.saveProfile(agentProfile));
            if (appProfileIds != null) {
                syncAppProfiles(tenantId, saved, appProfileIds, user);
            }
            logEntityActionService.logEntityAction(tenantId, saved.getId(), saved, actionType, user);
            return saved;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.AGENT_PROFILE), agentProfile, actionType, user, e);
            throw e;
        }
    }

    @Transactional
    @Override
    public void assignAppProfiles(AgentProfile agentProfile, List<AgentAppProfileId> appProfileIds, User user) throws Exception {
        TenantId tenantId = agentProfile.getTenantId();
        try {
            syncAppProfiles(tenantId, agentProfile, appProfileIds, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.AGENT_PROFILE), agentProfile, ActionType.RELATION_ADD_OR_UPDATE, user, e);
            throw e;
        }
    }

    @Transactional
    @Override
    public void setAppProfileRelatesOnAutoDiscovery(AgentProfile agentProfile, AgentAppProfileId appProfileId, boolean enable, User user) throws SconnectException {
        TenantId tenantId = agentProfile.getTenantId();
        try {
            AgentAppProfile appProfile = checkNotNull(appProfileService.findProfileById(tenantId, appProfileId));
            if (enable) {
                boolean conflict = appProfileService.findProfileRelationInfosByAgentProfileIdAndAppTypeAndTemplateVersion(
                                tenantId, agentProfile.getId(), appProfile.getAppType(), appProfile.getTemplateVersion())
                        .stream()
                        .filter(relationInfo -> !relationInfo.getId().equals(appProfileId))
                        .anyMatch(relationInfo -> relationInfo.getAdditionalInfo() != null
                                && relationInfo.getAdditionalInfo().path(AgentProfileService.RELATES_ON_AUTO_DISCOVERY).asBoolean(false));
                if (conflict) {
                    throw new DataValidationException("Another application profile based on the same template already relates on auto-discovery for this agent profile!");
                }
            }
            profileService.setAppProfileRelatesOnAutoDiscovery(tenantId, agentProfile.getId(), appProfileId, enable);
            logEntityActionService.logEntityAction(tenantId, agentProfile.getId(), agentProfile, ActionType.RELATION_ADD_OR_UPDATE, user, appProfileId.toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.AGENT_PROFILE), agentProfile, ActionType.RELATION_ADD_OR_UPDATE, user, e);
            throw e;
        }
    }

    private void syncAppProfiles(TenantId tenantId, AgentProfile agentProfile, List<AgentAppProfileId> requestedIds, User user) {
        Set<AgentAppProfileId> requested = new HashSet<>(requestedIds == null ? Collections.emptyList() : requestedIds);
        Set<AgentAppProfileId> current = appProfileService.findProfileRelationInfosByAgentProfileId(tenantId, agentProfile.getId()).stream()
                .map(AgentAppProfileRelationInfo::getId)
                .collect(Collectors.toSet());

        for (AgentAppProfileId toAdd : requested) {
            if (!current.contains(toAdd)) {
                profileService.assignAppProfileToAgentProfile(tenantId, agentProfile.getId(), toAdd);
                logEntityActionService.logEntityAction(tenantId, agentProfile.getId(), agentProfile, ActionType.RELATION_ADD_OR_UPDATE, user, toAdd.toString());
            }
        }
        for (AgentAppProfileId toRemove : current) {
            if (!requested.contains(toRemove)) {
                profileService.unassignAppProfileFromAgentProfile(tenantId, agentProfile.getId(), toRemove);
                logEntityActionService.logEntityAction(tenantId, agentProfile.getId(), agentProfile, ActionType.RELATION_DELETED, user, toRemove.toString());
            }
        }
    }

    @Transactional
    @Override
    public void delete(AgentProfile agentProfile, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = agentProfile.getTenantId();
        try {
            profileService.deleteProfile(tenantId, agentProfile.getId());
            logEntityActionService.logEntityAction(tenantId, agentProfile.getId(), agentProfile, actionType, user, agentProfile.getId().toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.AGENT_PROFILE), agentProfile, actionType, user, e, agentProfile.getId().toString());
            throw e;
        }
    }

    @Override
    public AgentProfile setDefaultAgentProfile(AgentProfile agentProfile, AgentProfile previousDefaultAgentProfile, User user) throws SconnectException {
        TenantId tenantId = agentProfile.getTenantId();
        AgentProfileId agentProfileId = agentProfile.getId();
        try {
            if (profileService.setDefaultAgentProfile(tenantId, agentProfileId)) {
                if (previousDefaultAgentProfile != null) {
                    previousDefaultAgentProfile = profileService.findProfileById(tenantId, previousDefaultAgentProfile.getId());
                    logEntityActionService.logEntityAction(tenantId, previousDefaultAgentProfile.getId(), previousDefaultAgentProfile,
                            ActionType.UPDATED, user);
                }
                agentProfile = profileService.findProfileById(tenantId, agentProfileId);
                logEntityActionService.logEntityAction(tenantId, agentProfileId, agentProfile, ActionType.UPDATED, user);
            }
            return agentProfile;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.AGENT_PROFILE), ActionType.UPDATED,
                    user, e, agentProfileId.toString());
            throw e;
        }
    }
}
