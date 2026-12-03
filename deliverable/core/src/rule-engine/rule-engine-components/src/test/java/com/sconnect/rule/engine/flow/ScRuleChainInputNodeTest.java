// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.flow;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.AbstractRuleNodeUpgradeTest;
import com.sconnect.rule.engine.api.RuleEngineAssetProfileCache;
import com.sconnect.rule.engine.api.RuleEngineDeviceProfileCache;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ScRuleChainInputNodeTest extends AbstractRuleNodeUpgradeTest {

    private final TenantId TENANT_ID = TenantId.fromUUID(UUID.fromString("4ba69ea5-6b27-42df-ab66-e7a727a67027"));
    private final DeviceId DEVICE_ID = new DeviceId(UUID.fromString("97731954-2147-4176-8f1a-d14f1b73e4e6"));
    private final AssetId ASSET_ID = new AssetId(UUID.fromString("841a47bd-4e8e-4ea5-88e6-420da0d70e51"));
    // A stable "current" rule chain ID: this node lives here. Must differ from any target used in tests.
    private final RuleChainId CURRENT_RULE_CHAIN_ID = new RuleChainId(UUID.fromString("11111111-1111-1111-1111-111111111111"));

    private ScRuleChainInputNode node;
    private ScRuleChainInputNodeConfiguration config;
    private ScNodeConfiguration nodeConfiguration;

    @Mock
    private ScContext ctxMock;
    @Mock
    private RuleEngineDeviceProfileCache deviceProfileCacheMock;
    @Mock
    private RuleEngineAssetProfileCache assetProfileCacheMock;

    @BeforeEach
    public void setUp() {
        node = spy(new ScRuleChainInputNode());
        config = new ScRuleChainInputNodeConfiguration().defaultConfiguration();
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));
    }

    @Test
    public void verifyDefaultConfig() {
        assertThat(config.getRuleChainId()).isNull();
        assertThat(config.isForwardMsgToDefaultRuleChain()).isFalse();
    }

    @ParameterizedTest
    @MethodSource
    public void givenValidConfig_whenInit_thenOk(String ruleChainIdStr, boolean forwardMsgToDefaultRuleChain) throws ScNodeException {
        //GIVEN
        config.setRuleChainId(ruleChainIdStr);
        config.setForwardMsgToDefaultRuleChain(forwardMsgToDefaultRuleChain);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        //WHEN
        assertThatCode(() -> node.init(ctxMock, nodeConfiguration))
                .doesNotThrowAnyException();

        //THEN
        verify(ctxMock).checkTenantEntity(new RuleChainId(UUID.fromString(ruleChainIdStr)));
    }

    private static Stream<Arguments> givenValidConfig_whenInit_thenOk() {
        return Stream.of(
                Arguments.of("45bba7c4-04bf-419b-ae03-6ceb9724f10e", false),
                Arguments.of("52d57e1b-70bb-480e-bcc4-6710e1dcc9d8", true)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"91acbce0-079fdb", "", "  ", "my test string"})
    public void givenInvalidRuleChainId_whenInit_thenThrowsException(String ruleChainIdStr) {
        //GIVEN
        config.setRuleChainId(ruleChainIdStr);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        //WHEN-THEN
        Assertions.assertThatThrownBy(() -> node.init(ctxMock, nodeConfiguration))
                .isInstanceOf(ScNodeException.class)
                .hasMessage("Failed to parse rule chain id: " + ruleChainIdStr);
    }

    @Test
    public void givenRuleChainIdIsNotSet_whenInit_thenThrowsException() {
        assertThatThrownBy(() -> node.init(ctxMock, nodeConfiguration))
                .isInstanceOf(ScNodeException.class)
                .hasMessage("Rule chain must be set!");
    }

    @Test
    public void givenForwardMsgToDefaultIsTrue_whenOnMsg_thenShouldTransferToDeviceDefaultRuleChain() throws ScNodeException {
        //GIVEN
        DeviceProfile deviceProfile = new DeviceProfile();
        RuleChainId defaultRuleChainId = new RuleChainId(UUID.fromString("196e3cd5-68b8-421e-a0cf-1d44fa377cdf"));
        deviceProfile.setDefaultRuleChainId(defaultRuleChainId);

        ScMsg msg = getMsg(DEVICE_ID);

        String ruleChainIdFromConfigStr = "acbc924f-7f95-4a9b-a854-e4822deb74c7";
        config.setRuleChainId(ruleChainIdFromConfigStr);
        config.setForwardMsgToDefaultRuleChain(true);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        when(ctxMock.getDeviceProfileCache()).thenReturn(deviceProfileCacheMock);
        when(deviceProfileCacheMock.get(any(TenantId.class), any(DeviceId.class))).thenReturn(deviceProfile);
        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        //WHEN
        node.onMsg(ctxMock, msg);

        //THEN
        ArgumentCaptor<RuleChainId> ruleChainArgumentCaptor = ArgumentCaptor.forClass(RuleChainId.class);
        verify(ctxMock).input(eq(msg), ruleChainArgumentCaptor.capture());
        RuleChainId expectedRuleChainId = ruleChainArgumentCaptor.getValue();
        assertThat(expectedRuleChainId).isEqualTo(defaultRuleChainId);

        RuleChainId ruleChainId = (RuleChainId) ReflectionTestUtils.getField(node, "ruleChainId");
        assertThat(ruleChainId).isEqualTo(new RuleChainId(UUID.fromString(ruleChainIdFromConfigStr)));
    }

    @Test
    public void givenForwardMsgToDefaultIsTrue_whenOnMsg_thenShouldTransferToAssetDefaultRuleChain() throws ScNodeException {
        //GIVEN
        AssetProfile assetProfile = new AssetProfile();
        RuleChainId defaultRuleChainId = new RuleChainId(UUID.fromString("f0a3cd58-980c-4730-a40c-8f59064d2065"));
        assetProfile.setDefaultRuleChainId(defaultRuleChainId);

        ScMsg msg = getMsg(ASSET_ID);

        String ruleChainIdFromConfigStr = "56f1c0b8-1a00-4ce0-b3ab-a1416d7cc429";
        config.setRuleChainId(ruleChainIdFromConfigStr);
        config.setForwardMsgToDefaultRuleChain(true);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        when(ctxMock.getAssetProfileCache()).thenReturn(assetProfileCacheMock);
        when(assetProfileCacheMock.get(any(TenantId.class), any(AssetId.class))).thenReturn(assetProfile);
        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        //WHEN
        node.onMsg(ctxMock, msg);

        //THEN
        ArgumentCaptor<RuleChainId> ruleChainArgumentCaptor = ArgumentCaptor.forClass(RuleChainId.class);
        verify(ctxMock).input(eq(msg), ruleChainArgumentCaptor.capture());
        RuleChainId expectedRuleChainId = ruleChainArgumentCaptor.getValue();
        assertThat(expectedRuleChainId).isEqualTo(defaultRuleChainId);

        RuleChainId ruleChainId = (RuleChainId) ReflectionTestUtils.getField(node, "ruleChainId");
        assertThat(ruleChainId).isEqualTo(new RuleChainId(UUID.fromString(ruleChainIdFromConfigStr)));
    }

    @Test
    public void givenForwardMsgToDefaultIsTrueWithoutDeviceDefaultRuleChain_whenOnMsg_thenShouldTransferToRuleChainFromConfig() throws ScNodeException {
        //GIVEN
        DeviceProfile deviceProfile = new DeviceProfile();

        ScMsg msg = getMsg(DEVICE_ID);

        String ruleChainIdFromConfigStr = "357c2785-e7cc-46a8-9797-957180dabdeb";
        RuleChainId ruleChainIdFromConfig = new RuleChainId(UUID.fromString(ruleChainIdFromConfigStr));
        config.setRuleChainId(ruleChainIdFromConfigStr);
        config.setForwardMsgToDefaultRuleChain(true);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        when(ctxMock.getDeviceProfileCache()).thenReturn(deviceProfileCacheMock);
        when(deviceProfileCacheMock.get(any(TenantId.class), any(DeviceId.class))).thenReturn(deviceProfile);
        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        //WHEN
        node.onMsg(ctxMock, msg);

        //THEN
        ArgumentCaptor<RuleChainId> ruleChainArgumentCaptor = ArgumentCaptor.forClass(RuleChainId.class);
        verify(ctxMock).input(eq(msg), ruleChainArgumentCaptor.capture());
        assertThat(ruleChainArgumentCaptor.getValue()).isEqualTo(ruleChainIdFromConfig);
    }

    @Test
    public void givenForwardMsgToDefaultIsTrueWithoutAssetDefaultRuleChain_whenOnMsg_thenShouldTransferToRuleChainFromConfig() throws ScNodeException {
        //GIVEN
        AssetProfile assetProfile = new AssetProfile();

        ScMsg msg = getMsg(ASSET_ID);

        String ruleChainIdFromConfigStr = "12883c3d-c10b-4d5b-b606-a59385a920bc";
        RuleChainId ruleChainIdFromConfig = new RuleChainId(UUID.fromString(ruleChainIdFromConfigStr));
        config.setRuleChainId(ruleChainIdFromConfigStr);
        config.setForwardMsgToDefaultRuleChain(true);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        when(ctxMock.getAssetProfileCache()).thenReturn(assetProfileCacheMock);
        when(assetProfileCacheMock.get(any(TenantId.class), any(AssetId.class))).thenReturn(assetProfile);
        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        //WHEN
        node.onMsg(ctxMock, msg);

        //THEN
        ArgumentCaptor<RuleChainId> ruleChainArgumentCaptor = ArgumentCaptor.forClass(RuleChainId.class);
        verify(ctxMock).input(eq(msg), ruleChainArgumentCaptor.capture());
        assertThat(ruleChainArgumentCaptor.getValue()).isEqualTo(ruleChainIdFromConfig);
    }

    @Test
    public void givenRuleChainInConfig_whenOnMsg_thenShouldTransferToRuleChainFromConfig() throws ScNodeException {
        //GIVEN
        String ruleChainIdFromConfigStr = "3c02c8b3-645c-4e67-aac5-f984f59471d1";
        RuleChainId ruleChainIdFromConfig = new RuleChainId(UUID.fromString(ruleChainIdFromConfigStr));

        ScMsg msg = getMsg(DEVICE_ID);

        config.setRuleChainId(ruleChainIdFromConfigStr);
        config.setForwardMsgToDefaultRuleChain(false);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        //WHEN
        node.onMsg(ctxMock, msg);

        //THEN
        ArgumentCaptor<RuleChainId> ruleChainArgumentCaptor = ArgumentCaptor.forClass(RuleChainId.class);
        verify(ctxMock).input(eq(msg), ruleChainArgumentCaptor.capture());
        assertThat(ruleChainArgumentCaptor.getValue()).isEqualTo(ruleChainIdFromConfig);
    }

    @Test
    public void givenForwardMsgToDefaultIsTrueAndDeviceDefaultRuleChainIsSameAsCurrent_whenOnMsg_thenTellFailureToPreventDirectLoop() throws ScNodeException {
        // GIVEN - device's default rule chain == the rule chain that contains this node (self-loop)
        // This is caught immediately, before any Kafka round-trip
        DeviceProfile deviceProfile = new DeviceProfile();
        deviceProfile.setDefaultRuleChainId(CURRENT_RULE_CHAIN_ID);

        ScMsg msg = getMsg(DEVICE_ID);

        String fallbackRuleChainIdStr = "acbc924f-7f95-4a9b-a854-e4822deb74c7";
        config.setRuleChainId(fallbackRuleChainIdStr);
        config.setForwardMsgToDefaultRuleChain(true);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctxMock.getTenantId()).thenReturn(TENANT_ID);
        when(ctxMock.getDeviceProfileCache()).thenReturn(deviceProfileCacheMock);
        when(deviceProfileCacheMock.get(any(TenantId.class), any(DeviceId.class))).thenReturn(deviceProfile);
        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        // WHEN
        node.onMsg(ctxMock, msg);

        // THEN - tellFailure immediately; ctx.input() must never be called
        verify(ctxMock).tellFailure(eq(msg), any(RuntimeException.class));
        verify(ctxMock, never()).input(any(), any());
    }

    @Test
    public void givenConfiguredRuleChainIsSameAsCurrent_whenOnMsg_thenTellFailureToPreventDirectLoop() throws ScNodeException {
        // GIVEN - static config points to the same rule chain that contains this node
        config.setRuleChainId(CURRENT_RULE_CHAIN_ID.getId().toString());
        config.setForwardMsgToDefaultRuleChain(false);
        nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        ScMsg msg = getMsg(DEVICE_ID);

        when(ctxMock.getSelf()).thenReturn(ruleNodeInCurrentChain());

        node.init(ctxMock, nodeConfiguration);

        // WHEN
        node.onMsg(ctxMock, msg);

        // THEN - tellFailure immediately; ctx.input() must never be called
        verify(ctxMock).tellFailure(eq(msg), any(RuntimeException.class));
        verify(ctxMock, never()).input(any(), any());
    }

    private static Stream<Arguments> givenFromVersionAndConfig_whenUpgrade_thenVerifyHasChangesAndConfig() {
        return Stream.of(
                //config for version 0
                Arguments.of(0,
                        "{\"ruleChainId\": null}",
                        true,
                        "{\"ruleChainId\": null, \"forwardMsgToDefaultRuleChain\": false}"
                ),
                //config for version 1 with upgrade from version 0
                Arguments.of(1,
                        "{\"ruleChainId\": null, \"forwardMsgToDefaultRuleChain\": false}",
                        false,
                        "{\"ruleChainId\": null, \"forwardMsgToDefaultRuleChain\": false}"
                )
        );
    }

    @Override
    protected ScNode getTestNode() {
        return node;
    }

    /** Creates a RuleNode that lives in {@link #CURRENT_RULE_CHAIN_ID}. */
    private RuleNode ruleNodeInCurrentChain() {
        RuleNode ruleNode = new RuleNode(new RuleNodeId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")));
        ruleNode.setRuleChainId(CURRENT_RULE_CHAIN_ID);
        return ruleNode;
    }

    private ScMsg getMsg(EntityId entityId) {
        return ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(entityId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_STRING)
                .build();
    }
}
