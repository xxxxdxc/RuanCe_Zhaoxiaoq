// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.integration.api.data.IntegrationMetaData;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.script.api.ScriptInvokeService;
import com.sconnect.script.api.js.JsInvokeService;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;

/**
 * Created by ashvayka on 02.12.17.
 */
public class ScriptDownlinkDataConverter extends AbstractDownlinkDataConverter {

    private ScriptDownlinkEvaluator evaluator;

    public ScriptDownlinkDataConverter(JsInvokeService jsInvokeService, ScExpressionInvokeService scExpressionInvokeService, LogSettingsComponent logSettings) {
        super(jsInvokeService, scExpressionInvokeService, logSettings);
    }

    @Override
    public void init(Converter configuration) {
        super.init(configuration);
        ScriptInvokeService scriptInvokeService = getScriptInvokeService(configuration);
        String encoderField = ScriptLanguage.JS.equals(scriptInvokeService.getLanguage()) ? "encoder" : "scExpressionEncoder";
        String encoder = configuration.getConfiguration().get(encoderField).asText();
        this.evaluator = new ScriptDownlinkEvaluator(configuration.getTenantId(), scriptInvokeService, configuration.getId(), encoder);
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
    protected JsonNode doConvertDownlink(ScMsg msg, IntegrationMetaData metadata) throws Exception {
        return evaluator.execute(msg, metadata);
    }

}
