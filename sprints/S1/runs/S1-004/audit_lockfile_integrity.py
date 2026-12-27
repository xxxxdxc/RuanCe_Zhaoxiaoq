#!/usr/bin/env python3
"""Compare every pnpm-lock.yaml integrity entry against registry metadata.

Read-only diagnostic: fetches dist.integrity for each <pkg>@<version> from the
npm registry and reports entries whose recorded hash differs. Output: JSON list
of mismatches + counters. Network-retries per entry.
"""
import json
import re
import sys
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

LOCK = "deliverable/webconsole/src/pnpm-lock.yaml"
OUT = "sprints/S1/runs/S1-004/lockfile_integrity_audit.json"
REG = "https://registry.npmjs.org"

entry_re = re.compile(r"^  '([^']+@[^']+)':\n    resolution: \{integrity: (sha512-[A-Za-z0-9+/=]+)\}", re.M)

entries = []
with open(LOCK, encoding="utf-8") as f:
    text = f.read()
for m in entry_re.finditer(text):
    entries.append((m.group(1), m.group(2)))
print(f"parsed {len(entries)} lockfile entries", flush=True)


def fetch(url, tries=4):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=25) as r:
                return json.load(r)
        except Exception as e:  # noqa: BLE001 - diagnostic, report and retry
            last = e
            time.sleep(2 + 2 * i)
    raise last


def check(item):
    key, recorded = item
    name, _, version = key.rpartition("@")
    try:
        meta = fetch(f"{REG}/{name}/{version}")
    except Exception as e:  # noqa: BLE001
        return {"key": key, "status": "fetch_error", "error": str(e)[:120]}
    integrity = (meta.get("dist") or {}).get("integrity")
    if not integrity:
        return {"key": key, "status": "no_dist_integrity"}
    if integrity != recorded:
        return {
            "key": key,
            "status": "MISMATCH",
            "lockfile": recorded,
            "registry": integrity,
        }
    return {"key": key, "status": "ok"}


results = []
with ThreadPoolExecutor(max_workers=16) as ex:
    for i, res in enumerate(ex.map(check, entries)):
        results.append(res)
        if (i + 1) % 200 == 0:
            print(f"progress {i + 1}/{len(entries)}", flush=True)

mismatches = [r for r in results if r["status"] == "MISMATCH"]
errors = [r for r in results if r["status"] in ("fetch_error", "no_dist_integrity")]
summary = {
    "total": len(results),
    "ok": len(results) - len(mismatches) - len(errors),
    "mismatch": len(mismatches),
    "fetch_error": len(errors),
    "mismatches": mismatches,
    "errors": errors,
}
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(summary, f, ensure_ascii=False, indent=1)
print(json.dumps({k: v for k, v in summary.items() if k not in ("mismatches", "errors")}, indent=1))
for r in mismatches:
    print("MISMATCH", r["key"])
sys.exit(0)
