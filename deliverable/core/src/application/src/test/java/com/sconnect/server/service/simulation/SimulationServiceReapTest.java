package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies orphan reaping is scoped to this deployment: it kills kernels this instance
 * recorded (even across a simulated JVM restart) and leaves every other kernel alive.
 */
class SimulationServiceReapTest {

    @TempDir
    Path tmp;

    @Test
    @SuppressWarnings("unchecked")
    void reapKillsOwnKernelsIncludingAfterRestartButNeverOthers() throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the reap test");

        Path firstPidFile = tmp.resolve("first.pids");
        Path secondPidFile = tmp.resolve("second.pids");

        SimulationService first = serviceWithPidFile(firstPidFile);
        SimulationService second = serviceWithPidFile(secondPidFile);
        Process firstKernel = startSleeper(python);
        Process secondKernel = startSleeper(python);
        try {
            // Both instances remember only the kernel they started.
            ownedPids(first).add(firstKernel.pid());
            ownedPids(second).add(secondKernel.pid());
            persist(first);
            persist(second);

            // Simulate a JVM restart: fresh objects, no in-memory PIDs, pid files retained.
            SimulationService firstAfterRestart = serviceWithPidFile(firstPidFile);
            SimulationService secondAfterRestart = serviceWithPidFile(secondPidFile);

            invokeReap(firstAfterRestart);

            assertTrue(firstKernel.waitFor(3, TimeUnit.SECONDS),
                    "this deployment's orphan should be reaped after restart");
            assertTrue(secondKernel.isAlive(), "another deployment's kernel must survive");
            assertTrue(ownedPids(firstAfterRestart).isEmpty(), "reaped PIDs must be cleared");
            assertFalse(Files.exists(firstPidFile), "reaped deployment's pid file must be removed");
            assertTrue(Files.exists(secondPidFile), "other deployment's pid file must be untouched");
        } finally {
            secondKernel.destroyForcibly();
            firstKernel.destroyForcibly();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void recycledPidWithDifferentStartInstantIsNotReaped() throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the reap test");

        Path pidFile = tmp.resolve("recycled.pids");
        SimulationService service = serviceWithPidFile(pidFile);
        Process foreignKernel = startSleeper(python);
        try {
            // Record a stale PID with a deliberately wrong start instant: the OS has
            // since recycled that PID for an unrelated process.
            Files.writeString(pidFile, foreignKernel.pid() + ":1\n", StandardCharsets.UTF_8);

            invokeReap(service);

            assertTrue(foreignKernel.isAlive(), "a recycled PID must not be killed");
        } finally {
            foreignKernel.destroyForcibly();
        }
    }

    private static SimulationService serviceWithPidFile(Path pidFile) throws Exception {
        SimulationService service = new SimulationService(new ObjectMapper());
        Field field = SimulationService.class.getDeclaredField("kernelPidFile");
        field.setAccessible(true);
        field.set(service, pidFile.toString());
        return service;
    }

    private static Set<Long> ownedPids(SimulationService service) throws Exception {
        Field field = SimulationService.class.getDeclaredField("ownedKernelPids");
        field.setAccessible(true);
        return (Set<Long>) field.get(service);
    }

    private static void persist(SimulationService service) throws Exception {
        Method method = SimulationService.class.getDeclaredMethod("persistOwnedPids");
        method.setAccessible(true);
        method.invoke(service);
    }

    private static void invokeReap(SimulationService service) throws Exception {
        Method reap = SimulationService.class.getDeclaredMethod("reapOrphanedKernels");
        reap.setAccessible(true);
        reap.invoke(service);
    }

    private static Process startSleeper(String python) throws Exception {
        return new ProcessBuilder(python, "-c", "import time; time.sleep(30)").start();
    }

    /** Rejects the Windows Store stub: running code must actually print the marker. */
    private static String usablePython() {
        for (String candidate : new String[]{"python", "python3"}) {
            try {
                Process check = new ProcessBuilder(candidate, "-c", "print('SIM_OK')").start();
                if (!check.waitFor(3, TimeUnit.SECONDS) || check.exitValue() != 0) {
                    check.destroyForcibly();
                    continue;
                }
                String output = new String(check.getInputStream().readAllBytes(),
                        java.nio.charset.StandardCharsets.UTF_8);
                if (output.contains("SIM_OK")) {
                    return candidate;
                }
            } catch (Exception ignored) {
                // try next candidate
            }
        }
        return null;
    }
}
