// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.util.ExceptionUtil;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.script.api.ScriptInvokeService;
import com.sconnect.script.api.js.JsInvokeService;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.event.ConverterDebugEvent;
import com.sconnect.server.common.data.script.ScriptLanguage;

import static com.sconnect.integration.api.util.ConvertUtil.toDebugMessage;

@Slf4j
public abstract class AbstractDataConverter implements TBDataConverter {

    private final LogSettingsComponent logSettings;
    private final JsInvokeService jsInvokeService;
    private final ScExpressionInvokeService scExpressionInvokeService;
    protected Converter configuration;

    public AbstractDataConverter(JsInvokeService jsInvokeService, ScExpressionInvokeService scExpressionInvokeService, LogSettingsComponent logSettings) {
        this.jsInvokeService = jsInvokeService;
        this.scExpressionInvokeService = scExpressionInvokeService;
        this.logSettings = logSettings;
    }

    protected ScriptInvokeService getScriptInvokeService(Converter configuration) {
        var cfgJson = configuration.getConfiguration();
        ScriptLanguage scriptLang = cfgJson.has("scriptLang") ? ScriptLanguage.valueOf(cfgJson.get("scriptLang").asText()) : ScriptLanguage.JS;
        ScriptInvokeService scriptInvokeService;
        if (ScriptLanguage.JS.equals(scriptLang)) {
            scriptInvokeService = jsInvokeService;
        } else {
            if (scExpressionInvokeService == null) {
                throw new RuntimeException("SC_EXPRESSION script engine is disabled!");
            } else {
                scriptInvokeService = scExpressionInvokeService;
            }
        }
        return scriptInvokeService;
    }


    @Override
    public void init(Converter configuration) {
        this.configuration = configuration;
    }

    @Override
    public String getName() {
        return configuration != null ? configuration.getName() : null;
    }

    protected String toString(Exception e) {
        return ExceptionUtil.toString(e, configuration.getId(),  logSettings.isExceptionStackTraceEnabled());
    }

    protected void persistDebug(ConverterContext context, String type, String inMessageType, byte[] inMessage,
                                String outMessageType, byte[] outMessage, String metadata, Exception exception) {
        var event = ConverterDebugEvent.builder()
                .tenantId(configuration.getTenantId())
                .entityId(configuration.getId().getId())
                .serviceId(context.getServiceId())
                .eventType(type)
                .inMsgType(inMessageType)
                .inMsg(toDebugMessage(inMessageType, inMessage))
                .outMsgType(outMessageType)
                .outMsg(toDebugMessage(outMessageType, outMessage))
                .metadata(metadata);
        if (exception != null) {
            event.error(toString(exception));
        }
        context.saveEvent(event.build(), new DebugEventCallback());
    }

    private static class DebugEventCallback implements IntegrationCallback<Void> {

        @Override
        public void onSuccess(Void msg) {
            if (log.isDebugEnabled()) {
                log.debug("Event has been saved successfully!");
            }
        }

        @Override
        public void onError(Throwable e) {
            log.error("Failed to save the debug event!", e);
        }
    }

}
