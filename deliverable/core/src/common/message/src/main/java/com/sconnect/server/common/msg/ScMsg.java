// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.msg;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.gen.MsgProtos;
import com.sconnect.server.common.msg.gen.MsgProtos.ScMsgProto;
import com.sconnect.server.common.msg.queue.ScMsgCallback;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@Data
@Slf4j
@JsonIgnoreProperties(ignoreUnknown = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class ScMsg implements Serializable {

    public static final String EMPTY_JSON_OBJECT = "{}";
    public static final String EMPTY_JSON_ARRAY = "[]";
    public static final String EMPTY_STRING = "";

    private final String queueName;
    private final UUID id;
    private final long ts;
    private final String type;
    private final ScMsgType internalType;
    private final EntityId originator;
    private final CustomerId customerId;
    private final ScMsgMetaData metaData;
    private final ScMsgDataType dataType;
    private final String data;
    private final RuleChainId ruleChainId;
    private final RuleNodeId ruleNodeId;

    private final UUID correlationId;
    private final Integer partition;

    private final List<CalculatedFieldId> previousCalculatedFieldIds;

    @Getter(value = AccessLevel.NONE)
    @JsonIgnore
    //This field is not serialized because we use queues and there is no need to do it
    private final ScMsgProcessingCtx ctx;

    //This field is not serialized because we use queues and there is no need to do it
    @JsonIgnore
    transient private final ScMsgCallback callback;

    public static ScMsgBuilder newMsg() {
        return new ScMsgBuilder();
    }

    public ScMsgBuilder transform() {
        return new ScMsgTransformer(this);
    }

    public ScMsgBuilder copy() {
        return new ScMsgBuilder(this);
    }

    public ScMsg transform(String queueName) {
        return transform()
                .queueName(queueName)
                .resetRuleNodeId()
                .build();
    }

    // used for enqueueForTellNext
    public static ScMsg newMsg(ScMsg scMsg, String queueName, RuleChainId ruleChainId, RuleNodeId ruleNodeId) {
        return scMsg.transform()
                .id(UUID.randomUUID())
                .queueName(queueName)
                .metaData(scMsg.getMetaData())
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .callback(ScMsgCallback.EMPTY)
                .build();
    }

    public ScMsgBuilder copyWithNewCtx() {
        return copy()
                .ctx(ctx.copy())
                .callback(ScMsgCallback.EMPTY);
    }

    private ScMsg(String queueName, UUID id, long ts, ScMsgType internalType, String type, EntityId originator, CustomerId customerId, ScMsgMetaData metaData, ScMsgDataType dataType, String data,
                  RuleChainId ruleChainId, RuleNodeId ruleNodeId, UUID correlationId, Integer partition, List<CalculatedFieldId> previousCalculatedFieldIds, ScMsgProcessingCtx ctx, ScMsgCallback callback) {
        this.id = id != null ? id : UUID.randomUUID();
        this.queueName = queueName;
        if (ts > 0) {
            this.ts = ts;
        } else {
            this.ts = System.currentTimeMillis();
        }
        this.internalType = internalType != null ? internalType : getInternalType(type);
        this.type = type != null ? type : this.internalType.name();
        this.originator = originator;
        if (customerId == null || customerId.isNullUid()) {
            if (originator != null && originator.getEntityType() == EntityType.CUSTOMER) {
                this.customerId = new CustomerId(originator.getId());
            } else {
                this.customerId = null;
            }
        } else {
            this.customerId = customerId;
        }
        this.metaData = metaData;
        this.dataType = dataType != null ? dataType : ScMsgDataType.JSON;
        this.data = data;
        this.ruleChainId = ruleChainId;
        this.ruleNodeId = ruleNodeId;
        this.correlationId = correlationId;
        this.partition = partition;
        this.previousCalculatedFieldIds = previousCalculatedFieldIds != null
                ? new CopyOnWriteArrayList<>(previousCalculatedFieldIds)
                : new CopyOnWriteArrayList<>();
        this.ctx = ctx != null ? ctx : new ScMsgProcessingCtx();
        this.callback = Objects.requireNonNullElse(callback, ScMsgCallback.EMPTY);
    }

    public static ScMsgProto toProto(ScMsg msg) {
        ScMsgProto.Builder builder = ScMsgProto.newBuilder();
        builder.setId(msg.getId().toString());
        builder.setTs(msg.getTs());
        builder.setType(msg.getType());
        builder.setEntityType(msg.getOriginator().getEntityType().name());
        builder.setEntityIdMSB(msg.getOriginator().getId().getMostSignificantBits());
        builder.setEntityIdLSB(msg.getOriginator().getId().getLeastSignificantBits());

        if (msg.getCustomerId() != null) {
            builder.setCustomerIdMSB(msg.getCustomerId().getId().getMostSignificantBits());
            builder.setCustomerIdLSB(msg.getCustomerId().getId().getLeastSignificantBits());
        }

        if (msg.getRuleChainId() != null) {
            builder.setRuleChainIdMSB(msg.getRuleChainId().getId().getMostSignificantBits());
            builder.setRuleChainIdLSB(msg.getRuleChainId().getId().getLeastSignificantBits());
        }

        if (msg.getRuleNodeId() != null) {
            builder.setRuleNodeIdMSB(msg.getRuleNodeId().getId().getMostSignificantBits());
            builder.setRuleNodeIdLSB(msg.getRuleNodeId().getId().getLeastSignificantBits());
        }

        if (msg.getMetaData() != null) {
            builder.setMetaData(MsgProtos.ScMsgMetaDataProto.newBuilder().putAllData(msg.getMetaData().getData()).build());
        }

        builder.setDataType(msg.getDataType().ordinal());
        builder.setData(msg.getData());

        if (msg.getCorrelationId() != null) {
            builder.setCorrelationIdMSB(msg.getCorrelationId().getMostSignificantBits());
            builder.setCorrelationIdLSB(msg.getCorrelationId().getLeastSignificantBits());
        }
        if (msg.getPartition() != null) {
            builder.setPartition(msg.getPartition());
        }

        if (msg.getPreviousCalculatedFieldIds() != null) {
            for (CalculatedFieldId calculatedFieldId : msg.getPreviousCalculatedFieldIds()) {
                MsgProtos.CalculatedFieldIdProto calculatedFieldIdProto = MsgProtos.CalculatedFieldIdProto.newBuilder()
                        .setCalculatedFieldIdMSB(calculatedFieldId.getId().getMostSignificantBits())
                        .setCalculatedFieldIdLSB(calculatedFieldId.getId().getLeastSignificantBits())
                        .build();
                builder.addCalculatedFields(calculatedFieldIdProto);
            }
        }

        builder.setCtx(msg.ctx.toProto());
        return builder.build();
    }

    public static ScMsg fromProto(String queueName, ScMsgProto proto, ScMsgCallback callback) {
        ScMsgMetaData metaData = new ScMsgMetaData(proto.getMetaData().getDataMap());
        EntityId entityId = EntityIdFactory.getByTypeAndUuid(proto.getEntityType(), new UUID(proto.getEntityIdMSB(), proto.getEntityIdLSB()));
        CustomerId customerId = null;
        RuleChainId ruleChainId = null;
        RuleNodeId ruleNodeId = null;
        UUID correlationId = null;
        Integer partition = null;
        List<CalculatedFieldId> calculatedFieldIds = new CopyOnWriteArrayList<>();
        if (proto.getCustomerIdMSB() != 0L && proto.getCustomerIdLSB() != 0L) {
            customerId = new CustomerId(new UUID(proto.getCustomerIdMSB(), proto.getCustomerIdLSB()));
        }
        if (proto.getRuleChainIdMSB() != 0L && proto.getRuleChainIdLSB() != 0L) {
            ruleChainId = new RuleChainId(new UUID(proto.getRuleChainIdMSB(), proto.getRuleChainIdLSB()));
        }
        if (proto.getRuleNodeIdMSB() != 0L && proto.getRuleNodeIdLSB() != 0L) {
            ruleNodeId = new RuleNodeId(new UUID(proto.getRuleNodeIdMSB(), proto.getRuleNodeIdLSB()));
        }
        if (proto.getCorrelationIdMSB() != 0L && proto.getCorrelationIdLSB() != 0L) {
            correlationId = new UUID(proto.getCorrelationIdMSB(), proto.getCorrelationIdLSB());
            partition = proto.getPartition();
        }

        for (MsgProtos.CalculatedFieldIdProto cfIdProto : proto.getCalculatedFieldsList()) {
            CalculatedFieldId calculatedFieldId = new CalculatedFieldId(new UUID(
                    cfIdProto.getCalculatedFieldIdMSB(),
                    cfIdProto.getCalculatedFieldIdLSB()
            ));
            calculatedFieldIds.add(calculatedFieldId);
        }
        ScMsgProcessingCtx ctx = ScMsgProcessingCtx.fromProto(proto.getCtx());
        ScMsgDataType dataType = ScMsgDataType.values()[proto.getDataType()];
        return new ScMsg(queueName, UUID.fromString(proto.getId()), proto.getTs(), null, proto.getType(), entityId, customerId,
                metaData, dataType, proto.getData(), ruleChainId, ruleNodeId, correlationId, partition, calculatedFieldIds, ctx, callback);
    }

    public int getAndIncrementRuleNodeCounter() {
        return ctx.getAndIncrementRuleNodeCounter();
    }

    public ScMsgCallback getCallback() {
        // May be null in case of deserialization;
        return Objects.requireNonNullElse(callback, ScMsgCallback.EMPTY);
    }

    public void pushToStack(RuleChainId ruleChainId, RuleNodeId ruleNodeId) {
        ctx.push(ruleChainId, ruleNodeId);
    }

    public boolean isAlreadyInStack(RuleChainId ruleChainId, RuleNodeId ruleNodeId) {
        return ctx.isAlreadyInStack(ruleChainId, ruleNodeId);
    }

    public ScMsgProcessingStackItem popFormStack() {
        return ctx.pop();
    }

    /**
     * Checks if the message is still valid for processing. May be invalid if the message pack is timed-out or canceled.
     *
     * @return 'true' if message is valid for processing, 'false' otherwise.
     */
    public boolean isValid() {
        return getCallback().isMsgValid();
    }

    public long getMetaDataTs() {
        String tsStr = metaData.getValue("ts");
        if (!StringUtils.isEmpty(tsStr)) {
            try {
                return Long.parseLong(tsStr);
            } catch (NumberFormatException ignored) {
            }
        }
        return ts;
    }

    private ScMsgType getInternalType(String type) {
        if (type != null) {
            try {
                return ScMsgType.valueOf(type);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return ScMsgType.NA;
    }

    public boolean isTypeOf(ScMsgType scMsgType) {
        return internalType.equals(scMsgType);
    }

    public boolean isTypeOneOf(ScMsgType... types) {
        for (ScMsgType type : types) {
            if (isTypeOf(type)) {
                return true;
            }
        }
        return false;
    }

    public static class ScMsgTransformer extends ScMsgBuilder {

        ScMsgTransformer(ScMsg scMsg) {
            super(scMsg);
        }

        /*
         * metadata is only copied if specified explicitly during transform
         * */
        @Override
        public ScMsgTransformer metaData(ScMsgMetaData metaData) {
            this.metaData = metaData.copy();
            return this;
        }

        /*
         * setting ruleNodeId to null when updating ruleChainId
         * */
        @Override
        public ScMsgBuilder ruleChainId(RuleChainId ruleChainId) {
            this.ruleChainId = ruleChainId;
            this.ruleNodeId = null;
            return this;
        }

        @Override
        public ScMsg build() {
            /*
             * always copying ctx when transforming
             * */
            if (this.ctx != null) {
                this.ctx = this.ctx.copy();
            }
            return super.build();
        }

    }

    public static class ScMsgBuilder {

        protected String queueName;
        protected UUID id;
        protected long ts;
        protected String type;
        protected ScMsgType internalType;
        protected EntityId originator;
        protected CustomerId customerId;
        protected ScMsgMetaData metaData;
        protected ScMsgDataType dataType;
        protected String data;
        protected RuleChainId ruleChainId;
        protected RuleNodeId ruleNodeId;
        protected UUID correlationId;
        protected Integer partition;
        protected List<CalculatedFieldId> previousCalculatedFieldIds;
        protected ScMsgProcessingCtx ctx;
        protected ScMsgCallback callback;

        ScMsgBuilder() {}

        ScMsgBuilder(ScMsg scMsg) {
            this.queueName = scMsg.queueName;
            this.id = scMsg.id;
            this.ts = scMsg.ts;
            this.type = scMsg.type;
            this.internalType = scMsg.internalType;
            this.originator = scMsg.originator;
            this.customerId = scMsg.customerId;
            this.metaData = scMsg.metaData;
            this.dataType = scMsg.dataType;
            this.data = scMsg.data;
            this.ruleChainId = scMsg.ruleChainId;
            this.ruleNodeId = scMsg.ruleNodeId;
            this.correlationId = scMsg.correlationId;
            this.partition = scMsg.partition;
            this.previousCalculatedFieldIds = scMsg.previousCalculatedFieldIds;
            this.ctx = scMsg.ctx;
            this.callback = scMsg.callback;
        }

        public ScMsgBuilder queueName(String queueName) {
            this.queueName = queueName;
            return this;
        }

        public ScMsgBuilder id(UUID id) {
            this.id = id;
            return this;
        }

        public ScMsgBuilder ts(long ts) {
            this.ts = ts;
            return this;
        }

        /**
         * <p><strong>Deprecated:</strong> This should only be used when you need to specify a custom message type that doesn't exist in the {@link ScMsgType} enum.
         * Prefer using {@link #type(ScMsgType)} instead.
         */
        @Deprecated
        public ScMsgBuilder type(String type) {
            this.type = type;
            this.internalType = null;
            return this;
        }

        public ScMsgBuilder type(ScMsgType internalType) {
            this.internalType = internalType;
            this.type = internalType.name();
            return this;
        }

        public ScMsgBuilder originator(EntityId originator) {
            this.originator = originator;
            return this;
        }

        public ScMsgBuilder customerId(CustomerId customerId) {
            this.customerId = customerId;
            return this;
        }

        public ScMsgBuilder metaData(ScMsgMetaData metaData) {
            this.metaData = metaData;
            return this;
        }

        public ScMsgBuilder copyMetaData(ScMsgMetaData metaData) {
            this.metaData = metaData.copy();
            return this;
        }

        public ScMsgBuilder dataType(ScMsgDataType dataType) {
            this.dataType = dataType;
            return this;
        }

        public ScMsgBuilder data(String data) {
            this.data = data;
            return this;
        }

        public ScMsgBuilder ruleChainId(RuleChainId ruleChainId) {
            this.ruleChainId = ruleChainId;
            return this;
        }

        public ScMsgBuilder ruleNodeId(RuleNodeId ruleNodeId) {
            this.ruleNodeId = ruleNodeId;
            return this;
        }

        public ScMsgBuilder resetRuleNodeId() {
            return ruleNodeId(null);
        }

        public ScMsgBuilder correlationId(UUID correlationId) {
            this.correlationId = correlationId;
            return this;
        }

        public ScMsgBuilder partition(Integer partition) {
            this.partition = partition;
            return this;
        }

        public ScMsgBuilder previousCalculatedFieldIds(List<CalculatedFieldId> previousCalculatedFieldIds) {
            this.previousCalculatedFieldIds = new CopyOnWriteArrayList<>(previousCalculatedFieldIds);
            return this;
        }

        public ScMsgBuilder ctx(ScMsgProcessingCtx ctx) {
            this.ctx = ctx;
            return this;
        }

        public ScMsgBuilder callback(ScMsgCallback callback) {
            this.callback = callback;
            return this;
        }

        public ScMsg build() {
            return new ScMsg(queueName, id, ts, internalType, type, originator, customerId, metaData, dataType, data, ruleChainId, ruleNodeId, correlationId, partition, previousCalculatedFieldIds, ctx, callback);
        }

        public String toString() {
            return "ScMsg.ScMsgBuilder(queueName=" + this.queueName + ", id=" + this.id + ", ts=" + this.ts +
                    ", type=" + this.type + ", internalType=" + this.internalType + ", originator=" + this.originator +
                    ", customerId=" + this.customerId + ", metaData=" + this.metaData + ", dataType=" + this.dataType +
                    ", data=" + this.data + ", ruleChainId=" + this.ruleChainId + ", ruleNodeId=" + this.ruleNodeId +
                    ", correlationId=" + this.correlationId + ", partition=" + this.partition + ", previousCalculatedFields=" + this.previousCalculatedFieldIds +
                    ", ctx=" + this.ctx + ", callback=" + this.callback + ")";
        }

    }

}
