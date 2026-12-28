import sys
print("python", sys.version.split()[0])
try:
    import pandapower
    print("pandapower", pandapower.__version__)
except Exception as e:
    print("pandapower import failed:", e)
