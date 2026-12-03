// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import com.jayway.jsonpath.spi.json.JacksonJsonNodeJsonProvider;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.concurrent.ExecutionException;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "json path",
        configClazz = ScJsonPathNodeConfiguration.class,
        nodeDescription = "Transforms incoming message body using JSONPath expression.",
        nodeDetails = "JSONPath expression specifies a path to an element or a set of elements in a JSON structure.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        icon = "functions",
        configDirective = "scTransformationNodeJsonPathConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/json-path/"
)
public class ScJsonPathNode implements ScNode {

    private Configuration configurationJsonPath;
    private JsonPath jsonPath;
    private String jsonPathValue;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScJsonPathNodeConfiguration.class);
        jsonPathValue = config.getJsonPath();
        if (!ScJsonPathNodeConfiguration.DEFAULT_JSON_PATH.equals(jsonPathValue)) {
            configurationJsonPath = Configuration.builder()
                    .jsonProvider(new JacksonJsonNodeJsonProvider())
                    .build();
            jsonPath = JsonPath.compile(config.getJsonPath());
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException {
        if (!ScJsonPathNodeConfiguration.DEFAULT_JSON_PATH.equals(jsonPathValue)) {
            try {
                Object jsonPathData = jsonPath.read(msg.getData(), configurationJsonPath);
                ctx.tellSuccess(msg.transform()
                        .data(JacksonUtil.toString(jsonPathData))
                        .build());
            } catch (PathNotFoundException e) {
                ctx.tellFailure(msg, e);
            }
        } else {
            ctx.tellSuccess(msg);
        }
    }

}
