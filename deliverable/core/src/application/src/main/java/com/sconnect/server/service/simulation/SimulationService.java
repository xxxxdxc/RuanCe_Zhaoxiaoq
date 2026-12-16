// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs a power-flow case by delegating to a long-lived simulation kernel.
 *
 * <p>The kernel is a Python process (pandapower) spoken to over line-delimited JSON.
 * It is started once: importing pandapower costs 6-11 seconds, while one power flow
 * costs 20-50 ms, so paying that import on every request would dominate the runtime.
 *
 * <p>Threading model: requests are serialised on {@code this} because the kernel handles
 * one case at a time. Every blocking read carries a timeout, and a timed-out read kills
 * the kernel — without that, one wedged kernel would hold the lock forever and drain the
 * Tomcat thread pool for every other endpoint as well.
 *
 * <p>The contract with the kernel is tool-independent. Replacing pandapower with a Java
 * kernel means re-implementing this class only — the controller, the page and the case
 * files stay untouched.
 */
@Slf4j
@Service
public class SimulationService {

    private static final String CASE_RESOURCE_DIR = "simulation/";
    private static final String READY_MARKER = "ready";
    private static final int EXPECTED_BUS_COUNT = 9;
    private static final int CHECK_BUS_ID = 5;
    private static final double EXPECTED_FREQUENCY_HZ = 60.0;
    private static final String VOLTAGE_UNIT = "kV";

    /** Dedicated pool for blocking reads: never shares threads with request handling. */
    private static final ExecutorService READER_POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "simulation-kernel-reader");
        t.setDaemon(true);
        return t;
    });

    private final ObjectMapper objectMapper;
    private final Map<String, JsonNode> caseCache = new ConcurrentHashMap<>();

    /** PIDs of kernels this instance actually started; never scan by process name. */
    private final Set<Long> ownedKernelPids = ConcurrentHashMap.newKeySet();

    /**
     * Persisted PID+startInstant pairs so a restarted JVM can reap its own orphans.
     * startInstant guards against PID reuse: a recycled PID has a different start time
     * and is therefore skipped, so another environment's kernel is never killed.
     */
    @Value("${simulation.kernel.pid-file:script/deploy/pids/simulation-kernel.pids}")
    private String kernelPidFile;

    @Value("${simulation.python.executable:python}")
    private String pythonExecutable;

    @Value("${simulation.python.script:script/simulation/simulate_worker.py}")
    private String scriptPath;

    @Value("${simulation.python.read-timeout-seconds:60}")
    private long readTimeoutSeconds;

    /**
     * Starting the kernel means importing pandapower, which takes 6-17 s on an idle
     * machine and over 40 s under memory pressure. Kept separate from the read timeout
     * so a slow import is never mistaken for a wedged kernel.
     */
    @Value("${simulation.python.startup-timeout-seconds:180}")
    private long startupTimeoutSeconds;

    private Process kernel;
    private BufferedWriter kernelIn;
    private BufferedReader kernelOut;

    public SimulationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Starts the kernel in the background so the first real request does not pay the
     * import cost. A failure here is logged, not thrown: a broken kernel must not stop
     * the service from starting, and {@link #run(String)} retries the start.
     */
    @PostConstruct
    void warmUp() {
        Thread starter = new Thread(() -> {
            try {
                synchronized (this) {
                    startKernelIfNeeded();
                }
                log.info("Simulation kernel warmed up ({} {})", pythonExecutable, scriptPath);
            } catch (Exception e) {
                log.warn("Simulation kernel failed to start during warm-up: {}", e.getMessage());
            }
        }, "simulation-kernel-warmup");
        starter.setDaemon(true);
        starter.start();
    }

    @PreDestroy
    void shutdown() {
        synchronized (this) {
            stopKernel();
        }
    }

    /**
     * Executes {@code caseId} and returns the output contract as-is.
     *
     * <p>A non-converged solve is a result, not an error: it comes back as
     * {@code converged=false} plus an {@code error} field for the page to render.
     * A broken kernel is an error and surfaces as an exception.
     */
    public JsonNode run(String caseId) throws SconnectException {
        JsonNode spec = loadCase(caseId);

        synchronized (this) {
            startKernelIfNeeded();
            try {
                kernelIn.write(spec.toString());
                kernelIn.newLine();
                kernelIn.flush();
            } catch (IOException e) {
                stopKernel();
                throw new SconnectException("Failed to send the case to the simulation kernel: " + e.getMessage(),
                        SconnectErrorCode.GENERAL);
            }

            JsonNode result = readResult();
            if (result == null) {
                stopKernel();
                throw new SconnectException("Simulation kernel terminated unexpectedly",
                        SconnectErrorCode.GENERAL);
            }
            return validateResult(caseId, result);
        }
    }

    /**
     * Enforces the result contract before a kernel answer is handed to the page.
     *
     * <p>A non-converged solve is a legitimate failure result and is returned unchanged.
     * A success claim must be backed by a complete, self-consistent nine-node result:
     * matching case and frequency, buses 1-9 exactly once, finite positive voltages,
     * finite per-unit/angle values, optional per-row unit equal to kV, and a
     * {@code check_node} that agrees with Bus 5. Anything else is a broken kernel
     * output and is reported as an error instead of being shown as a success.
     */
    private JsonNode validateResult(String caseId, JsonNode result) throws SconnectException {
        if (result == null || !result.isObject()) {
            throw invalidKernelResult("result is not a JSON object");
        }
        JsonNode converged = result.get("converged");
        if (converged == null || !converged.isBoolean()) {
            throw invalidKernelResult("converged must be a boolean");
        }
        if (!converged.booleanValue()) {
            return result;
        }
        requireMatchingCase(caseId, result);
        JsonNode checkBus = requireNineBuses(result);
        requireConsistentCheckNode(result, checkBus);
        return result;
    }

    /** Top-level identification: the answer must be for the requested case at the fixed frequency. */
    private void requireMatchingCase(String caseId, JsonNode result) throws SconnectException {
        JsonNode caseNode = result.get("case_id");
        if (caseNode == null || !caseNode.isTextual() || !caseId.equals(caseNode.textValue())) {
            throw invalidKernelResult("case_id does not match the requested case " + caseId);
        }
        JsonNode frequency = result.get("f_hz");
        if (frequency == null || !frequency.isNumber()
                || Double.compare(frequency.doubleValue(), EXPECTED_FREQUENCY_HZ) != 0) {
            throw invalidKernelResult("f_hz must be exactly " + EXPECTED_FREQUENCY_HZ);
        }
    }

    /** Buses 1-9 exactly once, each with finite values and a kV-unit voltage; returns Bus 5. */
    private JsonNode requireNineBuses(JsonNode result) throws SconnectException {
        JsonNode buses = result.get("buses");
        if (buses == null || !buses.isArray() || buses.size() != EXPECTED_BUS_COUNT) {
            throw invalidKernelResult("buses must contain exactly " + EXPECTED_BUS_COUNT + " entries");
        }
        Set<Integer> seenIds = new HashSet<>();
        JsonNode checkBus = null;
        for (JsonNode bus : buses) {
            int id = requireBusEntry(bus, seenIds);
            if (id == CHECK_BUS_ID) {
                checkBus = bus;
            }
        }
        for (int id = 1; id <= EXPECTED_BUS_COUNT; id++) {
            if (!seenIds.contains(id)) {
                throw invalidKernelResult("missing bus id " + id);
            }
        }
        if (checkBus == null) {
            throw invalidKernelResult("missing bus id " + CHECK_BUS_ID);
        }
        return checkBus;
    }

    /** Validates one bus row and records its id; returns the bus id. */
    private int requireBusEntry(JsonNode bus, Set<Integer> seenIds) throws SconnectException {
        if (bus == null || !bus.isObject()) {
            throw invalidKernelResult("each buses entry must be an object");
        }
        int id = requireBusId(bus.get("id"));
        if (!seenIds.add(id)) {
            throw invalidKernelResult("duplicate bus id " + id);
        }
        requireFiniteNumber(bus.get("vm_pu"), "buses[" + id + "].vm_pu");
        requireFiniteNumber(bus.get("va_degree"), "buses[" + id + "].va_degree");
        JsonNode voltage = bus.get("voltage_kv");
        if (voltage == null || !voltage.isNumber() || !Double.isFinite(voltage.doubleValue())
                || voltage.doubleValue() <= 0) {
            throw invalidKernelResult("buses[" + id + "].voltage_kv must be a finite positive number");
        }
        JsonNode unit = bus.get("unit");
        if (unit != null && !(unit.isTextual() && VOLTAGE_UNIT.equals(unit.textValue()))) {
            throw invalidKernelResult("buses[" + id + "].unit must be " + VOLTAGE_UNIT);
        }
        return id;
    }

    /** {@code check_node} must name Bus 5 in kV and repeat its voltage and per-unit value. */
    private void requireConsistentCheckNode(JsonNode result, JsonNode checkBus) throws SconnectException {
        JsonNode checkNode = result.get("check_node");
        if (checkNode == null || !checkNode.isObject()) {
            throw invalidKernelResult("check_node must be an object");
        }
        JsonNode checkBusId = checkNode.get("bus_id");
        if (checkBusId == null || !checkBusId.isIntegralNumber() || checkBusId.intValue() != CHECK_BUS_ID) {
            throw invalidKernelResult("check_node.bus_id must be " + CHECK_BUS_ID);
        }
        JsonNode checkUnit = checkNode.get("unit");
        if (checkUnit == null || !checkUnit.isTextual() || !VOLTAGE_UNIT.equals(checkUnit.textValue())) {
            throw invalidKernelResult("check_node.unit must be " + VOLTAGE_UNIT);
        }
        JsonNode checkVoltage = checkNode.get("voltage_kv");
        if (checkVoltage == null || !checkVoltage.isNumber() || !Double.isFinite(checkVoltage.doubleValue())
                || Double.compare(checkVoltage.doubleValue(), checkBus.get("voltage_kv").doubleValue()) != 0) {
            throw invalidKernelResult("check_node.voltage_kv must match Bus " + CHECK_BUS_ID);
        }
        JsonNode checkVmPu = checkNode.get("vm_pu");
        if (checkVmPu == null || !checkVmPu.isNumber() || !Double.isFinite(checkVmPu.doubleValue())
                || Double.compare(checkVmPu.doubleValue(), checkBus.get("vm_pu").doubleValue()) != 0) {
            throw invalidKernelResult("check_node.vm_pu must match Bus " + CHECK_BUS_ID);
        }
    }

    private int requireBusId(JsonNode node) throws SconnectException {
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt()) {
            throw invalidKernelResult("bus id must be an integer between 1 and " + EXPECTED_BUS_COUNT);
        }
        int id = node.intValue();
        if (id < 1 || id > EXPECTED_BUS_COUNT) {
            throw invalidKernelResult("bus id out of range: " + id);
        }
        return id;
    }

    private void requireFiniteNumber(JsonNode node, String label) throws SconnectException {
        if (node == null || !node.isNumber() || !Double.isFinite(node.doubleValue())) {
            throw invalidKernelResult(label + " must be a finite number");
        }
    }

    private SconnectException invalidKernelResult(String detail) {
        return new SconnectException("Simulation kernel returned an invalid result: " + detail,
                SconnectErrorCode.GENERAL);
    }

    /**
     * Reads one result line, skipping the kernel's readiness handshake if it is still
     * buffered (first call after a start or a restart).
     *
     * <p>The read runs on a separate thread so it can be abandoned on timeout; closing
     * the process is what actually unblocks the pending {@code readLine()}.
     */
    /**
     * Parses one line of kernel output, killing the kernel if the line is not JSON.
     * A kernel that emits garbage is worse than a dead one - it will keep answering
     * with nonsense - so it gets stopped rather than retried.
     */
    private JsonNode parseOrFail(String line) throws SconnectException {
        try {
            return objectMapper.readTree(line);
        } catch (IOException e) {
            stopKernel();
            throw new SconnectException("Simulation kernel produced unparseable output", SconnectErrorCode.GENERAL);
        }
    }

    private JsonNode readResult() throws SconnectException {
        String line = readLineWithTimeout(readTimeoutSeconds);
        if (line == null) {
            return null;
        }
        JsonNode node = parseOrFail(line);
        if (node.has(READY_MARKER)) {
            // The kernel sends a readiness line before the first real answer; skip it
            // and read again rather than treating it as the result.
            line = readLineWithTimeout(readTimeoutSeconds);
            if (line == null) {
                return null;
            }
            node = parseOrFail(line);
        }
        return node;
    }

    private String readLineWithTimeout(long timeoutSeconds) throws SconnectException {
        BufferedReader reader = kernelOut;
        Future<String> future = READER_POOL.submit(reader::readLine);
        try {
            return future.get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            stopKernel();
            throw new SconnectException("Simulation kernel did not answer within " + timeoutSeconds + "s",
                    SconnectErrorCode.GENERAL);
        } catch (ExecutionException e) {
            stopKernel();
            throw new SconnectException("Failed to read from the simulation kernel: " + e.getCause(),
                    SconnectErrorCode.GENERAL);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stopKernel();
            throw new SconnectException("Interrupted while waiting for the simulation kernel",
                    SconnectErrorCode.GENERAL);
        }
    }

    /**
     * Starts the kernel and waits for its readiness handshake, so a later request does
     * not accidentally consume the handshake line as a result.
     *
     * <p>On Windows a virtualenv's {@code python.exe} is a launcher that spawns the real
     * interpreter as a grandchild, which is why shutdown has to kill the whole tree.
     */
    private void startKernelIfNeeded() throws SconnectException {
        if (kernel != null && kernel.isAlive()) {
            return;
        }
        stopKernel();
        reapOrphanedKernels();
        ProcessBuilder builder = new ProcessBuilder(pythonExecutable, scriptPath);
        builder.redirectError(ProcessBuilder.Redirect.INHERIT);
        try {
            kernel = builder.start();
            ownedKernelPids.add(kernel.pid());
            persistOwnedPids();
            kernelIn = new BufferedWriter(new OutputStreamWriter(kernel.getOutputStream(), StandardCharsets.UTF_8));
            kernelOut = new BufferedReader(new InputStreamReader(kernel.getInputStream(), StandardCharsets.UTF_8));
            log.info("Simulation kernel started: {} {}", pythonExecutable, scriptPath);
        } catch (IOException e) {
            stopKernel();
            throw new SconnectException("Failed to start the simulation kernel: " + e.getMessage(),
                    SconnectErrorCode.GENERAL);
        }

        String handshake = readLineWithTimeout(startupTimeoutSeconds);
        if (handshake == null) {
            stopKernel();
            throw new SconnectException("Simulation kernel exited before it became ready",
                    SconnectErrorCode.GENERAL);
        }
        boolean ready;
        try {
            ready = objectMapper.readTree(handshake).has(READY_MARKER);
        } catch (IOException e) {
            ready = false;
        }
        if (!ready) {
            stopKernel();
            throw new SconnectException("Simulation kernel sent an unexpected handshake", SconnectErrorCode.GENERAL);
        }
    }

    /** Closes a kernel stream without masking the original failure. */
    private void closeQuietly(Closeable stream, String name) {
        if (stream == null) {
            return;
        }
        try {
            stream.close();
        } catch (IOException e) {
            log.debug("Failed to close simulation kernel {}: {}", name, e.getMessage());
        }
    }

    /**
     * Kills kernels left behind by a previous run of this deployment.
     *
     * <p>{@code @PreDestroy} never runs when the JVM is killed outright (taskkill / -9),
     * so a hard stop leaves the interpreter blocked on an inherited stdin pipe. Without
     * this sweep every restart would leak another ~160 MB process. The PIDs this instance
     * started are persisted to {@link #kernelPidFile} together with each process's start
     * instant; on the next start only PIDs whose start instant still matches are reaped.
     * That keeps the sweep scoped to this deployment: a recycled PID (different start
     * instant) or a kernel owned by another environment is left untouched.
     */
    private void reapOrphanedKernels() {
        Set<Long> toReap = new HashSet<>(ownedKernelPids);
        Path path = Paths.get(kernelPidFile);
        // Keep the original line for each PID so a failed kill can be retried with its
        // real start instant (a fabricated value would never match next time).
        java.util.Map<Long, String> recordedLines = new java.util.HashMap<>();
        StringBuilder retained = new StringBuilder();
        if (Files.exists(path)) {
            try {
                for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String[] parts = line.trim().split(":");
                    if (parts.length != 2) {
                        retained.append(line).append('\n');
                        continue;
                    }
                    try {
                        long pid = Long.parseLong(parts[0]);
                        long recordedStart = Long.parseLong(parts[1]);
                        boolean matched = ProcessHandle.of(pid).map(handle -> {
                            long actual = handle.info().startInstant()
                                    .map(Instant::toEpochMilli).orElse(-1L);
                            // 2s tolerance for clock/format drift; a different start instant
                            // means the PID was recycled and must not be killed.
                            return actual >= 0 && Math.abs(actual - recordedStart) <= 2000;
                        }).orElse(false);
                        if (matched) {
                            toReap.add(pid);
                            recordedLines.put(pid, line.trim());
                        } else {
                            // Process already gone or PID recycled: never kill it, and
                            // do not keep a stale record that could hit a future process.
                            continue;
                        }
                    } catch (NumberFormatException ignored) {
                        retained.append(line).append('\n');
                    }
                }
            } catch (Exception e) {
                log.debug("Failed to read simulation kernel pid file: {}", e.getMessage());
            }
        }
        Set<Long> failed = new HashSet<>();
        toReap.forEach(pid -> ProcessHandle.of(pid).ifPresent(handle -> {
            try {
                handle.descendants().forEach(ProcessHandle::destroyForcibly);
                handle.destroyForcibly();
            } catch (Exception e) {
                log.debug("Failed to reap owned kernel {}: {}", pid, e.getMessage());
                failed.add(pid);
            }
        }));
        // Only drop records whose kernels were actually reaped. A failed kill (or a
        // JVM crash mid-sweep) leaves the record intact so the next start retries.
        try {
            failed.forEach(pid -> retained.append(recordedLines.getOrDefault(pid,
                    pid + ":0")).append('\n'));
            if (retained.length() == 0) {
                Files.deleteIfExists(path);
            } else {
                Files.writeString(path, retained.toString(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            log.debug("Failed to update simulation kernel pid file: {}", e.getMessage());
        }
        // Keep only PIDs whose kill failed in memory; the rest are gone.
        ownedKernelPids.removeAll(toReap);
        ownedKernelPids.addAll(failed);
    }

    /** Writes the currently owned PIDs and their start instants to the pid file. */
    private void persistOwnedPids() {
        Path path = Paths.get(kernelPidFile);
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            StringBuilder sb = new StringBuilder();
            ownedKernelPids.forEach(pid -> ProcessHandle.of(pid).ifPresent(handle ->
                    handle.info().startInstant().ifPresent(inst ->
                            sb.append(pid).append(':').append(inst.toEpochMilli()).append('\n'))));
            Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.debug("Failed to persist simulation kernel pids: {}", e.getMessage());
        }
    }

    /**
     * Kills the kernel and every process it spawned.
     *
     * <p>{@code destroyForcibly()} alone is not enough on Windows: killing a virtualenv
     * launcher leaves the real interpreter running, blocked on stdin, and every retry
     * leaks another one.
     */
    private void stopKernel() {
        BufferedWriter stdin = kernelIn;
        BufferedReader stdout = kernelOut;
        kernelIn = null;
        kernelOut = null;
        Process current = kernel;
        kernel = null;

        if (current == null) {
            closeQuietly(stdin, "stdin");
            closeQuietly(stdout, "stdout");
            return;
        }

        // Kill first, close after. The reader thread blocks inside readLine() while
        // holding the reader's monitor, so closing the stream first would leave this
        // thread waiting on that monitor - and stopKernel runs inside the run() lock,
        // so the timeout exception would never be thrown and the endpoint would hang
        // for every later request. Killing first makes readLine return, then the
        // close is uncontended.
        try {
            current.toHandle().descendants().forEach(ProcessHandle::destroyForcibly);
        } catch (Exception e) {
            log.debug("Failed to enumerate simulation kernel descendants: {}", e.getMessage());
        }
        current.destroyForcibly();
        try {
            ownedKernelPids.remove(current.pid());
        } finally {
            persistOwnedPids();
        }

        closeQuietly(stdin, "stdin");
        closeQuietly(stdout, "stdout");
    }


    private JsonNode loadCase(String caseId) throws SconnectException {
        if (caseId == null || !caseId.matches("[a-z0-9_]+")) {
            throw new SconnectException("Invalid simulation case id", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        JsonNode cached = caseCache.get(caseId);
        if (cached != null) {
            return cached;
        }
        String resource = CASE_RESOURCE_DIR + caseId + ".json";
        ClassPathResource caseFile = new ClassPathResource(resource);
        if (!caseFile.exists()) {
            throw new SconnectException("Unknown simulation case: " + caseId, SconnectErrorCode.ITEM_NOT_FOUND);
        }
        try (InputStream in = caseFile.getInputStream()) {
            JsonNode parsed = objectMapper.readTree(in);
            caseCache.put(caseId, parsed);
            return parsed;
        } catch (IOException e) {
            throw new SconnectException("Failed to read case definition " + resource + ": " + e.getMessage(),
                    SconnectErrorCode.GENERAL);
        }
    }

}
