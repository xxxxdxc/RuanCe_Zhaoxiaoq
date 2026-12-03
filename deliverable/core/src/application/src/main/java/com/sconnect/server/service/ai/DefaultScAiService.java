// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import org.thingsboard.ai.common.client.TbAiClient;
import org.thingsboard.ai.common.client.TbAiClient.TbAiResponse;
import org.thingsboard.ai.common.data.usage.ApiUsageInfo;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.exception.SconnectRuntimeException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.transport.ScAiChannelRejectedException;
import com.sconnect.server.service.ai.transport.ScAiChannelUnavailableException;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.ai.transport.ScAiTurnLink;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
@ScCoreComponent
@RequiredArgsConstructor
class DefaultScAiService implements ScAiService {

    private final ScApiUsageStateService apiUsageStateService;
    private final ScApiUsageReportClient apiUsageReportClient;
    private final Optional<ScAiTokenProvider> tokenProvider;
    private final ScAiSettings aiSettings;
    private final ScAiOperations operations;

    @Override
    public JsonNode process(ScAiCall<TbAiResponse> call, SecurityUser user, boolean checkCredits) {
        checkEnabled();
        if (checkCredits) {
            checkApiUsage(user);
        }
        TbAiResponse response = call.apply(createCheckedTokenProvider(user));
        return processResponse(response, user);
    }

    @Override
    public Flux<ServerSentEvent<String>> processStream(UUID chatId, ScAiCall<Flux<ServerSentEvent<String>>> call, SecurityUser user,
                                                       ScAiTurnLink link, boolean checkCredits) {
        checkEnabled();
        if (checkCredits) {
            checkApiUsage(user);
        }
        TbAiClient.TokenProvider tokenProvider = createCheckedTokenProvider(user);
        return Flux.defer(() -> {
            // Eager subscribe so client cancel does not drop the trailing creditsUsed event.
            Sinks.Many<ServerSentEvent<String>> clientSink = Sinks.many().unicast().onBackpressureBuffer();

            call.apply(tokenProvider)
                    .timeout(Duration.ofSeconds(aiSettings.getSseInactivityTimeoutSeconds()))
                    .subscribe(
                            event -> {
                                if (log.isTraceEnabled()) {
                                    log.trace("[{}] Received SSE event '{}'{}: {}", chatId, event.event(),
                                            event.comment() != null ? " (comment: '" + event.comment() + "')" : "", truncate(event.data()));
                                }
                                var processed = processEvent(event, user);
                                if (processed != null) {
                                    clientSink.tryEmitNext(processed);
                                }
                            },
                            error -> {
                                clientSink.tryEmitNext(errorEvent(toUserFriendlyMessage(error)));
                                clientSink.tryEmitComplete();
                            },
                            clientSink::tryEmitComplete
                    );

            Flux<ServerSentEvent<String>> client = clientSink.asFlux();
            return link != null ? client.doOnCancel(link::clientLeft) : client;
        });
    }

    @Override
    public boolean isEnabled() {
        return aiSettings.isEnabled();
    }

    @Override
    public ApiUsageInfo getApiUsageInfo(SecurityUser user) {
        if (!isEnabled()) {
            return new ApiUsageInfo(Map.of(), 0);
        }
        try {
            return JacksonUtil.IGNORE_UNKNOWN_PROPERTIES_AND_ENUMS_JSON_MAPPER.treeToValue(
                    process(tokenProvider -> operations.execute(new ScAiOperation(ChannelProtocol.USAGE_GET, null), user, tokenProvider), user, false), ApiUsageInfo.class);
        } catch (Exception e) {
            log.warn("[{}][{}] Couldn't get AI API usage info", user.getTenantId(), user.getId(), e);
            return new ApiUsageInfo(Map.of(), 0);
        }
    }

    private void checkEnabled() {
        if (!isEnabled()) {
            throw new SconnectRuntimeException("AI feature is disabled", SconnectErrorCode.PERMISSION_DENIED);
        }
    }

    /**
     * Reads the token before the call reaches the channel pool, so a token the user may not have (e.g. AI is not in the
     * subscription plan) fails the call with its own error rather than as a channel that cannot be opened, and is
     * checked on every call rather than only when a channel opens.
     */
    private TbAiClient.TokenProvider createCheckedTokenProvider(SecurityUser user) {
        ScAiTokenProvider provider = tokenProvider.orElseThrow(() -> new SconnectRuntimeException("AI feature is not available", SconnectErrorCode.BAD_REQUEST_PARAMS));
        provider.getToken(user);
        return ScAiTokenProviderFactory.userScoped(provider, user);
    }

    private ServerSentEvent<String> processEvent(ServerSentEvent<String> event, SecurityUser user) {
        if ("creditsUsed".equals(event.event())) {
            JsonNode node = JacksonUtil.toJsonNode(event.data());
            if (node == null || !node.isObject() || !node.has("creditsUsed") || !node.get("creditsUsed").isIntegralNumber()) {
                log.error("Malformed creditsUsed event: {}", event);
                throw new IllegalStateException("Internal error");
            }
            reportCreditsUsed(user, node.get("creditsUsed").asInt());
            return null;
        }
        return event;
    }

    private static ServerSentEvent<String> errorEvent(String message) {
        return ServerSentEvent.<String>builder()
                .event("error")
                .data(JacksonUtil.toString(JacksonUtil.newObjectNode().put("message", message)))
                .build();
    }

    private static String toUserFriendlyMessage(Throwable e) {
        if (e instanceof TimeoutException) {
            return "Request timed out";
        } else if (e instanceof ScAiChannelUnavailableException) {
            return "Service unavailable";
        } else if (e instanceof ScAiChannelRejectedException || e instanceof SconnectRuntimeException) {
            return e.getMessage();
        }
        return "Internal error";
    }

    private JsonNode processResponse(TbAiResponse response, SecurityUser user) {
        reportCreditsUsed(user, response.getCreditsUsed());
        if (response.isSuccess()) {
            return response.getValue();
        } else {
            throw new SconnectRuntimeException(response.getError(), toErrorCode(response.getStatus()));
        }
    }

    static SconnectErrorCode toErrorCode(int status) {
        return switch (status) {
            case 400, 413, 415, 422 -> SconnectErrorCode.BAD_REQUEST_PARAMS;
            case 404 -> SconnectErrorCode.ITEM_NOT_FOUND;
            case 409 -> SconnectErrorCode.VERSION_CONFLICT;
            case 429 -> SconnectErrorCode.TOO_MANY_REQUESTS;
            default -> SconnectErrorCode.GENERAL;
        };
    }

    private void checkApiUsage(SecurityUser user) {
        if (!apiUsageStateService.getApiUsageState(user.getTenantId()).isAiEnabled()) {
            throw new SconnectRuntimeException("Out of AI credits", SconnectErrorCode.TOO_MANY_REQUESTS);
        }
    }

    private void reportCreditsUsed(User user, int creditsUsed) {
        if (creditsUsed > 0) {
            apiUsageReportClient.report(user.getTenantId(), user.getCustomerId(), ApiUsageRecordKey.AI_CREDITS_COUNT, creditsUsed);
        }
    }

    private static final String TRUNCATE_MARKER = "... (truncated)";

    private String truncate(String data) {
        return StringUtils.abbreviate(data, TRUNCATE_MARKER, aiSettings.getSseLogMaxDataLength());
    }

}
