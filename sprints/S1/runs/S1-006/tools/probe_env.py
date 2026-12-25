# S1-006 QA probe: report pandapower/pypower/python versions of a given interpreter.
import sys

print("python=", sys.version.split()[0])
try:
    import pandapower
    print("pandapower=", pandapower.__version__)
except Exception as e:  # noqa: BLE001
    print("pandapower= MISSING:", e)
try:
    import pypower
    print("pypower=", getattr(pypower, "__version__", "unknown"))
except Exception as e:  # noqa: BLE001
    print("pypower= MISSING:", e)
