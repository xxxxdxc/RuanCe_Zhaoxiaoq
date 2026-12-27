#!/usr/bin/env python3
"""Targeted integrity check for the pnpm-failing subset (run 8 defect evidence)."""
import json
import re
import sys
import time
import urllib.request

LOCK = "deliverable/webconsole/src/pnpm-lock.yaml"
REG = "https://registry.npmjs.org"
KEYS = [
    "@babel/plugin-transform-logical-assignment-operators@7.29.7",
    "@babel/plugin-transform-unicode-property-regex@7.29.7",
    "@changesets/changelog-git@0.2.1",
    "@ctrl/tinycolor@4.2.0",
    "@v-c/mutate-observer@1.0.2",
    "@v-c/switch@1.0.1",
    "@oxlint/binding-linux-arm-gnueabihf@1.80.0",
    "@parcel/watcher-darwin-arm64@2.6.0",
    "@yuku-parser/binding-linux-arm-musl@0.8.7",
    "cookie-es@2.0.1",
    "functions-have-names@1.2.3",
    "h3@1.15.11",
    "json-parse-even-better-errors@2.3.1",
    "mime@4.1.0",
    "node-cleanup@2.1.2",
    "prosemirror-view@1.42.2",
    "util-deprecate@1.0.2",
    "vue-eslint-parser@10.4.1",
    "yallist@5.0.0",
]

with open(LOCK, encoding="utf-8") as f:
    lock = f.read()


def lockfile_integrity(key):
    # entry header line may be 'key':  followed by a resolution line with the
    # integrity as first or later field
    pat = re.compile(r"['\"]?%s['\"]?:\s*\n\s*resolution: \{([^}]*)\}" % re.escape(key))
    m = pat.search(lock)
    if not m:
        return None
    fields = m.group(1)
    im = re.search(r"integrity: (sha512-[A-Za-z0-9+/=]+)", fields)
    return im.group(1) if im else None


def registry_integrity(name, version, tries=3):
    url = f"{REG}/{name}/{version}"
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=25) as r:
                return (json.load(r).get("dist") or {}).get("integrity")
        except Exception as e:  # noqa: BLE001
            err = str(e)
            time.sleep(2)
    return f"FETCH_ERROR:{err}"


out = []
for key in KEYS:
    name, _, version = key.rpartition("@")
    lk = lockfile_integrity(key)
    rg = registry_integrity(name, version)
    status = "NOT_PARSED" if lk is None else ("MISMATCH" if rg != lk else "ok")
    out.append({"key": key, "status": status, "lockfile": lk, "registry": rg})
    print(f"{status:10} {key}", flush=True)

with open("sprints/S1/runs/S1-004/lockfile_subset_check.json", "w", encoding="utf-8") as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
mism = [o for o in out if o["status"] == "MISMATCH"]
print(f"summary: {len(out)} checked, {len(mism)} mismatch")
