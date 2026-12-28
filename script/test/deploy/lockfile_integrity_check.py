#!/usr/bin/env python3
"""Verify every pnpm-lock.yaml integrity entry against registry metadata.

S1-007 / D2 verification tool (developer unit test; needs network access to
the registry). Parses every entry under `packages:` in the lock, fetches
`dist.integrity` for each <pkg>@<version> from the registry, and reports any
entry whose recorded digest differs.

`--fix` rewrites ONLY the mismatched entries in place, each new value being
the digest served by the registry metadata for that exact version. This is a
surgical correction of the 19+ digests corrupted by the baseline import; it
is not `pnpm install --update-checksums`, which would re-key the whole
lockfile to whatever the registry currently returns and weaken the integrity
guarantee for every other package.

Exit codes:
  0  every entry matches the registry
  1  at least one mismatch (RED state of the D2 fix)
  2  usage / parse error (implausibly few entries parsed)
  4  fetch errors - verification incomplete, results not trustworthy
"""
import argparse
import json
import re
import sys
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

KEY_RE = re.compile(r"^  ('([^']+)'|([^'\s][^\s]*)):$")
INTEGRITY_RE = re.compile(r"^    resolution: \{integrity: (sha512-[A-Za-z0-9+/=]+)")


def parse_lock(path):
    """Return ({key: integrity}, [keys without integrity], lock_text_lines)."""
    integrities = {}
    entries_no_integrity = []
    lines = open(path, encoding="utf-8").read().splitlines(keepends=True)
    in_packages = False
    current_key = None
    for line in lines:
        stripped = line.rstrip("\n")
        if not stripped:
            continue  # blank lines carry no section state
        if not stripped.startswith(" "):
            in_packages = stripped == "packages:"
            current_key = None
            continue
        if not in_packages:
            continue
        if stripped.startswith("  ") and not stripped.startswith("    "):
            m = KEY_RE.match(stripped)
            current_key = None
            if m:
                current_key = m.group(2) if m.group(2) else m.group(3)
            continue
        if current_key is not None:
            m = INTEGRITY_RE.match(stripped)
            if m:
                integrities[current_key] = m.group(1)
            elif stripped.startswith("    resolution:") and "integrity:" not in stripped:
                entries_no_integrity.append(current_key)
    return integrities, entries_no_integrity, lines


def fetch(registry, url, tries=4):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.load(r)
        except Exception as e:  # noqa: BLE001 - diagnostic tool, retry then report
            last = e
            time.sleep(1 + 2 * i)
    raise RuntimeError(f"{url}: {last}")


def check_one(registry, item):
    key, recorded = item
    name, _, version = key.rpartition("@")
    if not name or not version:
        return {"key": key, "status": "unparsed_key"}
    try:
        meta = fetch(registry, f"{registry}/{name}/{version}")
    except Exception as e:  # noqa: BLE001
        return {"key": key, "status": "fetch_error", "error": str(e)[:160]}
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


def rewrite(lines, fixes):
    """Replace corrupted digests in place, keyed by entry name."""
    fixed = set()
    out = []
    in_packages = False
    current_key = None
    for line in lines:
        stripped = line.rstrip("\n")
        if not stripped:
            out.append(line)
            continue  # blank lines carry no section state
        if not stripped.startswith(" "):
            in_packages = stripped == "packages:"
            current_key = None
            out.append(line)
            continue
        if not in_packages:
            out.append(line)
            continue
        if stripped.startswith("  ") and not stripped.startswith("    "):
            m = KEY_RE.match(stripped)
            current_key = None
            if m:
                current_key = m.group(2) if m.group(2) else m.group(3)
            out.append(line)
            continue
        if current_key in fixes and INTEGRITY_RE.match(stripped):
            new = fixes[current_key]["registry"]
            # the regex only swaps the digest itself, so any trailing fields
            # (e.g. `, tarball: ...}`) on the resolution line stay intact
            line = INTEGRITY_RE.sub(f"    resolution: {{integrity: {new}", line)
            out.append(line)
            fixed.add(current_key)
            continue
        out.append(line)
    return out, fixed


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--lock", default="deliverable/webconsole/src/pnpm-lock.yaml")
    ap.add_argument("--registry", default="https://registry.npmjs.org")
    ap.add_argument("--fix", action="store_true", help="rewrite mismatched digests in place")
    ap.add_argument("--report", help="write the JSON report to this file")
    ap.add_argument("--jobs", type=int, default=24)
    args = ap.parse_args()

    integrities, no_integrity, lines = parse_lock(args.lock)
    if len(integrities) < 100:
        print(f"parse error: only {len(integrities)} integrity entries found in {args.lock}",
              file=sys.stderr)
        return 2
    print(f"parsed {len(integrities)} integrity entries "
          f"({len(no_integrity)} entries without integrity, skipped)")

    items = sorted(integrities.items())
    results = []
    with ThreadPoolExecutor(max_workers=args.jobs) as ex:
        done = 0
        for res in ex.map(lambda it: check_one(args.registry, it), items):
            results.append(res)
            done += 1
            if done % 500 == 0:
                print(f"progress {done}/{len(items)}", flush=True)

    mismatches = [r for r in results if r["status"] == "MISMATCH"]
    fetch_errors = [r for r in results if r["status"] == "fetch_error"]
    other = [r for r in results if r["status"] in ("no_dist_integrity", "unparsed_key")]
    ok = len(results) - len(mismatches) - len(fetch_errors) - len(other)
    summary = {
        "lock": args.lock,
        "registry": args.registry,
        "total": len(results),
        "ok": ok,
        "mismatch": len(mismatches),
        "fetch_error": len(fetch_errors),
        "no_integrity_entries_skipped": len(no_integrity),
        "other": other,
        "mismatches": mismatches,
        "fetch_errors": fetch_errors,
    }
    text = json.dumps(summary, ensure_ascii=False, indent=1)
    if args.report:
        with open(args.report, "w", encoding="utf-8") as f:
            f.write(text + "\n")
    for r in mismatches:
        print(f"MISMATCH {r['key']}")
    for r in fetch_errors:
        print(f"FETCH_ERROR {r['key']}: {r.get('error', '')}")
    print(f"summary: total={summary['total']} ok={ok} mismatch={len(mismatches)} "
          f"fetch_error={len(fetch_errors)}")

    if args.fix and mismatches:
        fixes = {r["key"]: r for r in mismatches if r.get("registry")}
        new_lines, fixed = rewrite(lines, fixes)
        missing = set(fixes) - fixed
        if missing:
            print(f"fix aborted, entries not rewritten: {sorted(missing)}", file=sys.stderr)
            return 2
        with open(args.lock, "w", encoding="utf-8", newline="") as f:
            f.write("".join(new_lines))
        print(f"rewrote {len(fixed)} corrupted digests in {args.lock}")

    if fetch_errors:
        return 4
    return 1 if mismatches else 0


if __name__ == "__main__":
    sys.exit(main())
