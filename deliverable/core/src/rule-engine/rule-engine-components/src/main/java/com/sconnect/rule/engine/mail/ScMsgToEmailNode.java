// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.mail;

import com.fasterxml.jackson.core.type.TypeReference;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScEmail;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.BlobEntityId;
import com.sconnect.server.common.data.id.ReportId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "to email",
        configClazz = ScMsgToEmailNodeConfiguration.class,
        nodeDescription = "Transforms message to email message",
        nodeDetails = "Transforms message to email message. If transformation completed successfully output message type will be set to <code>SEND_EMAIL</code>.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeToEmailConfig",
        icon = "email",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/to-email/"
)
public class ScMsgToEmailNode implements ScNode {

    private static final String IMAGES = "images";
    private static final String DYNAMIC = "dynamic";

    public static final String ATTACHMENTS = "attachments";
    public static final String REPORTS = "reports";
    private static final String EMAIL_TIMEZONE = "emailTimezone";

    private static final Pattern dateVarPattern = Pattern.compile("%d\\{([^\\}]*)\\}");

    private ScMsgToEmailNodeConfiguration config;
    private boolean dynamicMailBodyType;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = ScNodeUtils.convert(configuration, ScMsgToEmailNodeConfiguration.class);
        dynamicMailBodyType = DYNAMIC.equals(config.getMailBodyType());
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        ScEmail email = convert(msg);
        ScMsg emailMsg = buildEmailMsg(ctx, msg, email);
        ctx.tellNext(emailMsg, ScNodeConnectionType.SUCCESS);
    }

    private ScMsg buildEmailMsg(ScContext ctx, ScMsg msg, ScEmail email) {
        String emailJson = JacksonUtil.toString(email);
        return ctx.transformMsg(msg, ScMsgType.SEND_EMAIL, msg.getOriginator(), msg.getMetaData().copy(), emailJson);
    }

    private ScEmail convert(ScMsg msg) {
        TimeZone tz = null;
        String emailTimezone = msg.getMetaData().getValue(EMAIL_TIMEZONE);
        if (!StringUtils.isEmpty(emailTimezone)) {
            tz = TimeZone.getTimeZone(emailTimezone);
        }
        Date currentDate = new Date();

        ScEmail.ScEmailBuilder builder = ScEmail.builder();
        builder.from(fromTemplate(this.config.getFromTemplate(), msg));
        builder.to(fromTemplate(this.config.getToTemplate(), msg));
        builder.cc(fromTemplate(this.config.getCcTemplate(), msg));
        builder.bcc(fromTemplate(this.config.getBccTemplate(), msg));
        String htmlStr = dynamicMailBodyType ?
                fromTemplate(config.getIsHtmlTemplate(), msg) : config.getMailBodyType();
        builder.html(Boolean.parseBoolean(htmlStr));
        builder.subject(fromTemplateWithDate(this.config.getSubjectTemplate(), msg, currentDate, tz));
        builder.body(fromTemplateWithDate(this.config.getBodyTemplate(), msg, currentDate, tz));
        String attachmentsStr = msg.getMetaData().getValue(ATTACHMENTS);
        if (StringUtils.isNotEmpty(attachmentsStr)) {
            builder.attachments(Arrays.stream(attachmentsStr.split(","))
                    .map(UUID::fromString)
                    .map(BlobEntityId::new).collect(Collectors.toList()));
        }
        String reportsStr = msg.getMetaData().getValue(REPORTS); // TODO: update documentation
        if (StringUtils.isNotEmpty(reportsStr)) {
            builder.reports(Arrays.stream(reportsStr.split(","))
                    .map(id -> new ReportId(UUID.fromString(id)))
                    .toList());
        }
        String imagesStr = msg.getMetaData().getValue(IMAGES);
        if (!StringUtils.isEmpty(imagesStr)) {
            Map<String, String> imgMap = JacksonUtil.fromString(imagesStr, new TypeReference<HashMap<String, String>>() {});
            builder.images(imgMap);
        }
        return builder.build();
    }

    private String fromTemplate(String template, ScMsg msg) {
        return StringUtils.isNotEmpty(template) ? ScNodeUtils.processPattern(template, msg) : null;
    }

    private String fromTemplateWithDate(String template, ScMsg msg, Date currentDate, TimeZone tz) {
        return StringUtils.isNotEmpty(template) ?
                processDatePatterns(ScNodeUtils.processPattern(template, msg), currentDate, tz) : null;
    }

    private String processDatePatterns(String datePattern, Date currentDate, TimeZone tz) {
        String result = datePattern;
        Matcher matcher = dateVarPattern.matcher(datePattern);
        while (matcher.find()) {
            String toReplace = matcher.group(0);
            SimpleDateFormat dateFormat = new SimpleDateFormat(matcher.group(1));
            if (tz != null) {
                dateFormat.setTimeZone(tz);
            }
            String replacement = dateFormat.format(currentDate);
            result = result.replace(toReplace, replacement);
        }
        return result;
    }

}
