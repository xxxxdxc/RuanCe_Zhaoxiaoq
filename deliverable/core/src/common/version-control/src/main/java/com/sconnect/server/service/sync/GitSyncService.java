// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync;

import com.sconnect.server.service.sync.versioncontrol.GitRepository.FileType;
import com.sconnect.server.service.sync.versioncontrol.GitRepository.RepoFile;

import java.util.List;

public interface GitSyncService {

    void registerSync(String key, String repoUri, String branch, long fetchFrequencyMs, Runnable onUpdate);

    List<RepoFile> listFiles(String key, String path, int depth, FileType type);

    byte[] getFileContent(String key, String path);

    String getGithubRawContentUrl(String key, String path);

}
