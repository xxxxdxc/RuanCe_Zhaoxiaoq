# S1R-05: terminate the previous S1R-01 vite preview holding port 3001.
# Identity verified in this run's evidence: node.exe winpid 9016 (child of pnpm.exe winpid 13364,
# started 13:05:19 = S1R-01 preview launch window, per before-snapshot.txt / ps -W).
# Only these two PIDs are touched; any other process is left alone.
import ctypes, sys

k32 = ctypes.windll.kernel32
PROCESS_TERMINATE = 0x0001
targets = [9016, 13364]

for pid in targets:
    h = k32.OpenProcess(PROCESS_TERMINATE, False, pid)
    if not h:
        print(f"pid={pid}: OpenProcess failed (err={ctypes.GetLastError()}) - skip")
        continue
    ok = k32.TerminateProcess(h, 1)
    k32.CloseHandle(h)
    print(f"pid={pid}: TerminateProcess -> {'ok' if ok else f'failed err={ctypes.GetLastError()}'}")
