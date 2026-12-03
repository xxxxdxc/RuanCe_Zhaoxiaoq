// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.integration.api.data.UplinkMetaData;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.script.api.ScriptInvokeService;
import com.sconnect.script.api.js.JsInvokeService;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.script.ScriptLanguage;

public class ScriptUplinkDataConverter extends AbstractUplinkDataConverter {

    private ScriptUplinkEvaluator evaluator;

    public ScriptUplinkDataConverter(JsInvokeService jsInvokeService, ScExpressionInvokeService scExpressionInvokeService, LogSettingsComponent logSettings) {
        super(jsInvokeService, scExpressionInvokeService, logSettings);
    }

    @Override
    public void init(Converter configuration) {
        super.init(configuration);
        ScriptInvokeService scriptInvokeService = getScriptInvokeService(configuration);
        String decoderField = ScriptLanguage.JS.equals(scriptInvokeService.getLanguage()) ? "decoder" : "scExpressionDecoder";
        String decoder = configuration.getConfiguration().get(decoderField).asText();
        this.evaluator = new ScriptUplinkEvaluator(configuration.getTenantId(), scriptInvokeService, configuration.getId(), decoder);
    }

    @Override
    public void update(Converter configuration) {
        destroy();
        init(configuration);
    }

    @Override
    public void destroy() {
        if (this.evaluator != null) {
            this.evaluator.destroy();
        }
    }

    @Override
    public ListenableFuture<String> doConvertUplink(byte[] data, UplinkMetaData metadata) throws Exception {
        return evaluator.execute(data, metadata);
    }

}
