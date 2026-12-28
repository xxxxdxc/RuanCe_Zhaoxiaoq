import ctypes, json, sys

c_size_t = ctypes.c_size_t

class PERFINFO(ctypes.Structure):
    _fields_ = [('cb', ctypes.c_ulong), ('CommitTotal', c_size_t), ('CommitLimit', c_size_t),
                ('CommitPeak', c_size_t), ('PhysTotal', c_size_t), ('PhysAvailable', c_size_t),
                ('PhysPeak', c_size_t), ('SwapTotal', c_size_t), ('SwapFree', c_size_t),
                ('SwapPeak', c_size_t), ('KernelPaged', c_size_t), ('KernelNonpaged', c_size_t),
                ('KernelTotal', c_size_t), ('PageSize', c_size_t), ('HandleCount', ctypes.c_ulong),
                ('ProcessCount', ctypes.c_ulong), ('ThreadCount', ctypes.c_ulong)]

pi = PERFINFO()
pi.cb = ctypes.sizeof(PERFINFO)
psapi = ctypes.windll.psapi
if not psapi.GetPerformanceInfo(ctypes.byref(pi), pi.cb):
    print('GetPerformanceInfo failed'); sys.exit(1)
ps = pi.PageSize
gb = 102.0**3
print(json.dumps({
    'phys_total_gb': round(pi.PhysTotal * ps / gb, 2),
    'phys_avail_gb': round(pi.PhysAvailable * ps / gb, 2),
    'commit_total_gb': round(pi.CommitTotal * ps / gb, 2),
    'commit_limit_gb': round(pi.CommitLimit * ps / gb, 2),
    'commit_pct': round(100.0 * pi.CommitTotal / max(pi.CommitLimit, 1), 1),
}, indent=1))
