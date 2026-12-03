// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.util;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import org.rocksdb.Options;
import org.rocksdb.WriteOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.edgequery.InMemoryEdgeQueryComponent;

import java.nio.file.Files;
import java.nio.file.Path;

@Component
@InMemoryEdgeQueryComponent
public class EdgeQueryRocksDb extends ScRocksDb {

    @Getter
    private boolean isNew;

    public EdgeQueryRocksDb(@Value("${queue.edgeQuery.local.rocksdb_path:${user.home}/.rocksdb/edgeQuery}") String path) {
        super(path, new Options().setCreateIfMissing(true), new WriteOptions());
    }

    @PostConstruct
    @Override
    public void init() {
        isNew = !Files.exists(Path.of(path));
        super.init();
    }

    @PreDestroy
    @Override
    public void close() {
        super.close();
    }

}
