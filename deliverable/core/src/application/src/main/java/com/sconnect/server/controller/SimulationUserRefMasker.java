// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.sconnect.server.service.security.model.SecurityUser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Stable, non-reversible log identifier for the acting user (S1R-03, AUD-09).
 *
 * <p>SRS AC04 forbids account emails in logs and on the page. Log lines still need to
 * say who ran or was denied a simulation, so the controller logs a {@code userRef}
 * instead: {@code u-} plus the first 12 hex characters of the SHA-256 digest over the
 * user's email (or the user id when no email is set). The mapping is deterministic —
 * one user always yields the same reference, so log lines stay correlatable across
 * runs — but the digest cannot be turned back into the address, and no part of the
 * address (not even the local part) survives into the reference.
 */
final class SimulationUserRefMasker {

    /** Digest bytes kept: 6 bytes = 12 hex characters, collision-safe for log correlation. */
    private static final int REF_BYTES = 6;

    private SimulationUserRefMasker() {
    }

    /**
     * Returns the masked {@code userRef} for the acting user: a stable
     * {@code u-<12 hex>} reference derived from the email (or user id as fallback).
     * Never contains the email or any substring of it.
     */
    static String of(SecurityUser user) {
        String source;
        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            source = user.getEmail();
        } else {
            source = String.valueOf(user != null && user.getId() != null ? user.getId() : "unknown");
        }
        return "u-" + shortDigest(source);
    }

    private static String shortDigest(String value) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // Every compliant JVM ships SHA-256; this is unreachable in practice.
            throw new IllegalStateException("SHA-256 digest is unavailable", e);
        }
        byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash, 0, REF_BYTES);
    }
}
