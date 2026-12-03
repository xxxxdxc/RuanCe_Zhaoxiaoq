// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.instructions;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.ScVersionUtils;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.EdgeUpgradeInfo;
import com.sconnect.server.common.data.edge.EdgeInstructions;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.edge.EdgeEditionStyle;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.install.InstallScripts;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
@ConditionalOnProperty(prefix = "edges", value = "enabled", havingValue = "true")
@ScCoreComponent
public class DefaultEdgeUpgradeInstructionsService extends BaseEdgeInstallUpgradeInstructionsService implements EdgeUpgradeInstructionsService {

    private static final Map<String, EdgeUpgradeInfo> upgradeVersionHashMap = new HashMap<>();

    private static final String UPGRADE_DIR = "upgrade";

    private final AttributesService attributesService;

    public DefaultEdgeUpgradeInstructionsService(AttributesService attributesService, InstallScripts installScripts) {
        super(installScripts);
        this.attributesService = attributesService;
    }

    @Override
    public EdgeInstructions getUpgradeInstructions(String edgeVersion, String upgradeMethod) {
        String platformEdgeVersionFormatted = ScVersionUtils.extractStartingDigits(platformEdgeVersion);
        String currentEdgeVersion = convertEdgeVersionToDocsFormat(edgeVersion);
        return switch (upgradeMethod.toLowerCase()) {
            case "docker" -> getDockerUpgradeInstructions(platformEdgeVersionFormatted, currentEdgeVersion);
            case "ubuntu", "centos" ->
                    getLinuxUpgradeInstructions(platformEdgeVersionFormatted, currentEdgeVersion, upgradeMethod.toLowerCase());
            default -> throw new IllegalArgumentException("Unsupported upgrade method for Edge: " + upgradeMethod);
        };
    }

    @Override
    public void updateVersionGraph(Map<String, List<EdgeUpgradeInfo>> versionGraph) {
        updateInstructionMap(EdgeVersionGraphResolver.resolve(versionGraph, platformEdgeVersion));
    }

    private void updateInstructionMap(Map<String, EdgeUpgradeInfo> map) {
        for (String key : map.keySet()) {
            upgradeVersionHashMap.put(key, map.get(key));
        }
    }

    @Override
    public boolean isUpgradeAvailable(TenantId tenantId, EdgeId edgeId) throws Exception {
        Optional<AttributeKvEntry> attributeKvEntryOpt = attributesService.find(tenantId, edgeId, AttributeScope.SERVER_SCOPE, DataConstants.EDGE_VERSION_ATTR_KEY).get();
        if (attributeKvEntryOpt.isPresent()) {
            String edgeVersionFormatted = convertEdgeVersionToDocsFormat(attributeKvEntryOpt.get().getValueAsString());
            String platformEdgeVersionFormatted = ScVersionUtils.extractStartingDigits(platformEdgeVersion);
            return ScVersionUtils.compare(edgeVersionFormatted, "3.6.0") >= 0
                    && ScVersionUtils.compare(edgeVersionFormatted, platformEdgeVersionFormatted) < 0;
        }
        return false;
    }

    private EdgeInstructions getDockerUpgradeInstructions(String platformEdgeVersion, String currentEdgeVersion) {
        EdgeUpgradeInfo edgeUpgradeInfo = upgradeVersionHashMap.get(currentEdgeVersion);
        if (edgeUpgradeInfo == null || edgeUpgradeInfo.getNextEdgeVersion() == null || platformEdgeVersion.equals(currentEdgeVersion)) {
            return new EdgeInstructions("Edge upgrade instruction for " + currentEdgeVersion + "EDGE is not available.");
        }
        StringBuilder result = new StringBuilder(readFile(resolveFile("docker", "upgrade_preparing.md")));
        while (edgeUpgradeInfo.getNextEdgeVersion() != null && !platformEdgeVersion.equals(currentEdgeVersion)) {
            String edgeVersion = edgeUpgradeInfo.getNextEdgeVersion();
            EdgeEditionStyle edition = EdgeEditionStyle.getEdgeEditionStyle(edgeVersion);
            EdgeEditionStyle fromEdition = EdgeEditionStyle.getEdgeEditionStyle(currentEdgeVersion);
            String dockerUpgradeInstructions = readFile(resolveFile("docker", "instructions.md"));
            if (edgeUpgradeInfo.isRequiresUpdateDb()) {
                String upgradeDb = readFile(resolveFile("docker", "upgrade_db.md"));
                dockerUpgradeInstructions = dockerUpgradeInstructions.replace("${UPGRADE_DB}", upgradeDb);
            } else {
                dockerUpgradeInstructions = dockerUpgradeInstructions.replace("${UPGRADE_DB}", "");
            }
            dockerUpgradeInstructions = edition.replacePlaceholders(dockerUpgradeInstructions);
            dockerUpgradeInstructions = dockerUpgradeInstructions.replace("${SC_EDGE_VERSION}", edgeVersion + edition.getVersionSuffix());
            dockerUpgradeInstructions = dockerUpgradeInstructions.replace("${FROM_TB_EDGE_VERSION}", currentEdgeVersion + fromEdition.getVersionSuffix());
            currentEdgeVersion = edgeVersion;
            edgeUpgradeInfo = upgradeVersionHashMap.get(edgeUpgradeInfo.getNextEdgeVersion());
            result.append(dockerUpgradeInstructions);
        }
        EdgeEditionStyle edition = EdgeEditionStyle.getEdgeEditionStyle(currentEdgeVersion);
        String startService = edition.replacePlaceholders(readFile(resolveFile("docker", "start_service.md")));
        startService = startService.replace("${SC_EDGE_VERSION}", currentEdgeVersion + edition.getVersionSuffix());
        result.append(startService);
        return new EdgeInstructions(result.toString());
    }

    private EdgeInstructions getLinuxUpgradeInstructions(String platformEdgeVersion, String currentEdgeVersion, String os) {
        EdgeUpgradeInfo edgeUpgradeInfo = upgradeVersionHashMap.get(currentEdgeVersion);
        if (edgeUpgradeInfo == null || edgeUpgradeInfo.getNextEdgeVersion() == null || platformEdgeVersion.equals(currentEdgeVersion)) {
            return new EdgeInstructions("Edge upgrade instruction for " + currentEdgeVersion + "EDGE is not available.");
        }
        String upgrade_preparing = readFile(resolveFile("upgrade_preparing.md"));
        upgrade_preparing = upgrade_preparing.replace("${OS}", os.equals("centos") ? "RHEL/CentOS 7/8" : "Ubuntu");
        StringBuilder result = new StringBuilder(upgrade_preparing);
        while (edgeUpgradeInfo.getNextEdgeVersion() != null && !platformEdgeVersion.equals(currentEdgeVersion)) {
            String edgeVersion = edgeUpgradeInfo.getNextEdgeVersion();
            EdgeEditionStyle edition = EdgeEditionStyle.getEdgeEditionStyle(edgeVersion);
            String linuxUpgradeInstructions = readFile(resolveFile(os, "instructions.md"));
            if (edgeUpgradeInfo.isRequiresUpdateDb()) {
                String upgradeDb = readFile(resolveFile("upgrade_db.md"));
                linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${UPGRADE_DB}", upgradeDb);
            } else {
                linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${UPGRADE_DB}", "");
            }
            linuxUpgradeInstructions = edition.replacePlaceholders(linuxUpgradeInstructions);
            linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${SC_EDGE_TAG}", getTagVersion(edgeVersion));
            linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${FROM_TB_EDGE_TAG}", getTagVersion(currentEdgeVersion));
            linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${SC_EDGE_VERSION}", edgeVersion + edition.getVersionSuffix());
            linuxUpgradeInstructions = linuxUpgradeInstructions.replace("${FROM_TB_EDGE_VERSION}", currentEdgeVersion);
            currentEdgeVersion = edgeVersion;
            edgeUpgradeInfo = upgradeVersionHashMap.get(edgeUpgradeInfo.getNextEdgeVersion());
            result.append(linuxUpgradeInstructions);
        }
        String startService = readFile(resolveFile("start_service.md"));
        result.append(startService);
        return new EdgeInstructions(result.toString());
    }

    @Override
    protected String getBaseDirName() {
        return UPGRADE_DIR;
    }

}
