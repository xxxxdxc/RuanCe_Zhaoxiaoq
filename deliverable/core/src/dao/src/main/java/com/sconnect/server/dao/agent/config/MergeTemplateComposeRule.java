// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.agent.AppConfigMergeCtx;
import com.sconnect.server.common.data.agent.HasAgentAppConfig;
import com.sconnect.server.common.data.agent.config.AgentAppConfig;
import com.sconnect.server.common.data.agent.config.DockerComposeConfig;
import com.sconnect.server.common.data.agent.step.AgentAppStepType;
import com.sconnect.server.common.data.agent.step.ComposeTypeChoiceStep;
import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.dao.agent.StepLinkedListUtils;
import com.sconnect.server.exception.SconnectRuntimeException;

import java.util.Iterator;
import java.util.Optional;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class MergeTemplateComposeRule implements AppConfigMergeRule {

    @Override
    public boolean supports(HasAgentAppConfig hasAgentAppConfig, AppConfigMergeCtx ctx) {
        return isTemplateComposeMergeRequested(ctx);
    }

    private static boolean isTemplateComposeMergeRequested(AppConfigMergeCtx ctx) {
        return ctx != null && ctx.getTemplate() != null && StringUtils.isNoneBlank(ctx.getSelectedComposeType());
    }

    @Override
    public void apply(HasAgentAppConfig hasAgentAppConfig, AppConfigMergeCtx ctx) {
        AgentAppTemplate template = ctx.getTemplate();
        Optional<ComposeTypeChoiceStep> choiceStep = StepLinkedListUtils.getByType(
                AgentAppStepType.COMPOSE_TEMPLATE, ComposeTypeChoiceStep.class, template.getStartSteps()
        );
        if (choiceStep.isEmpty()) {
            log.trace("Compose Choice Step from template or Compose Step from app couldn't be found: choice: {}", choiceStep);
            return;
        }
        ComposeTypeChoiceStep composeTypeChoiceStep = choiceStep.get();
        mergeComposeBySelectedType(hasAgentAppConfig, composeTypeChoiceStep, ctx);
    }

    private void mergeComposeBySelectedType(HasAgentAppConfig hasAgentAppConfig, ComposeTypeChoiceStep choiceStep, AppConfigMergeCtx ctx) {
        String selectedComposeType = ctx.getSelectedComposeType();
        JsonNode templateCompose = getTemplateComposeByType(choiceStep, selectedComposeType);
        AgentAppConfig appConfig = hasAgentAppConfig.getConfig();

        if (appConfig == null) {
            DockerComposeConfig config = new DockerComposeConfig();
            config.setCompose(templateCompose.deepCopy());
            config.setComposeType(selectedComposeType);
            hasAgentAppConfig.setConfig(config);
            return;
        }
        mergeExisting(appConfig, templateCompose, selectedComposeType);
    }

    private void mergeExisting(AgentAppConfig appConfig, JsonNode templateCompose, String selectedComposeType) {
        if (!(appConfig instanceof DockerComposeConfig appDockerConfig)) {
            throw new IllegalStateException("Can't set compose to the non-compose configuration " + appConfig);
        }
        appDockerConfig.setComposeType(selectedComposeType);
        JsonNode appCompose = appDockerConfig.getCompose();

        if (appCompose == null || appCompose.isNull() || !appCompose.isObject()) {
            appDockerConfig.setCompose(templateCompose.deepCopy());
            return;
        }
        deepMerge((ObjectNode) appCompose, templateCompose);
    }

    /**
     * Overlays {@code templateNode} onto {@code appNode}:
     * <ul>
     *   <li>Every key declared by the template replaces the corresponding app value (deep-copied).</li>
     *   <li>Keys the app has but the template doesn't are preserved as-is.</li>
     * </ul>
     * Credential env vars wiped by this overlay are re-populated downstream by
     * {@link MergeCredentialsToConfigRule} whenever the merge context carries a
     * {@code relatedEntityId}.
     */
    private void deepMerge(ObjectNode appNode, JsonNode templateNode) {
        Iterator<String> templateFields = templateNode.fieldNames();
        while (templateFields.hasNext()) {
            String key = templateFields.next();
            appNode.set(key, templateNode.get(key).deepCopy());
        }
    }

    private JsonNode getTemplateComposeByType(ComposeTypeChoiceStep choiceStep, String selectedComposeType) {
        return choiceStep.getTemplateByType(selectedComposeType)
                .orElseThrow(() -> new SconnectRuntimeException(
                        String.format("There's no '%s' compose type in: %s", selectedComposeType, choiceStep.getComposeTypes()),
                        SconnectErrorCode.BAD_REQUEST_PARAMS)
                );
    }
}
