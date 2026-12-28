# S1R-05: stop a single identified probe process (arg: winpid). Identity must be verified via jps before running.
import ctypes, sys

pid = int(sys.argv[1])
k32 = ctypes.windll.kernel32
h = k32.OpenProcess(0x0001, False, pid)
if not h:
    print(f"pid={pid}: OpenProcess failed (err={ctypes.GetLastError()})")
    sys.exit(1)
ok = k32.TerminateProcess(h, 1)
k32.CloseHandle(h)
print(f"pid={pid}: TerminateProcess -> {'ok' if ok else f'failed err={ctypes.GetLastError()}'}")
sys.exit(0 if ok else 1)
