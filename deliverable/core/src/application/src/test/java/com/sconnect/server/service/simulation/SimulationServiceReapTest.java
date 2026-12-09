package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies that orphan reaping never touches a kernel owned by another instance. */
class SimulationServiceReapTest {

    @Test
    @SuppressWarnings("unchecked")
    void reapKillsOnlyKernelsOwnedByThisInstance() throws Exception {
        String python = hasPython();
        Assumptions.assumeTrue(python != null, "python is required for the two-instance reap test");

        SimulationService first = new SimulationService(new ObjectMapper());
        SimulationService second = new SimulationService(new ObjectMapper());
        Process firstKernel = startFakeKernel(python);
        Process secondKernel = startFakeKernel(python);
        try {
            // Each instance remembers only the kernel it started.
            ownedPids(first).add(firstKernel.pid());
            ownedPids(second).add(secondKernel.pid());

            invokeReap(first);

            assertTrue(firstKernel.waitFor(3, TimeUnit.SECONDS),
                    "this instance's orphan should be reaped");
            assertTrue(secondKernel.isAlive(), "another instance's kernel must survive");
            assertTrue(ownedPids(first).isEmpty(), "reaped PIDs must be cleared");
        } finally {
            secondKernel.destroyForcibly();
            firstKernel.destroyForcibly();
        }
    }

    private static Set<Long> ownedPids(SimulationService service) throws Exception {
        Field field = SimulationService.class.getDeclaredField("ownedKernelPids");
        field.setAccessible(true);
        return (Set<Long>) field.get(service);
    }

    private static void invokeReap(SimulationService service) throws Exception {
        Method reap = SimulationService.class.getDeclaredMethod("reapOrphanedKernels");
        reap.setAccessible(true);
        reap.invoke(service);
    }

    private static Process startFakeKernel(String python) throws Exception {
        // A harmless sleeper stands in for a kernel; only its PID matters here.
        return new ProcessBuilder(python, "-c", "import time; time.sleep(30)").start();
    }

    private static String hasPython() {
        for (String candidate : new String[]{"python", "python3"}) {
            try {
                Process p = new ProcessBuilder(candidate, "--version").start();
                if (p.waitFor(2, TimeUnit.SECONDS)) {
                    return candidate;
                }
            } catch (Exception ignored) {
                // try next candidate
            }
        }
        return null;
    }
}
