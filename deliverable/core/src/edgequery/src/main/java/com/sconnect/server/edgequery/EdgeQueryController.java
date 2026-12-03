// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.edgequery.state.EdgeQueryStateService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/edgeQuery")
public class EdgeQueryController {

    private final EdgeQueryStateService edgeQueryStateService;

    @GetMapping("/ready")
    public ResponseEntity<Void> isReady() {
        if (edgeQueryStateService.isReady()) {
            return ResponseEntity.ok().build();
        } else {
            return ResponseEntity.badRequest().build();
        }
    }

}
