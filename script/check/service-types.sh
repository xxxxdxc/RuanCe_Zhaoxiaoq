#!/usr/bin/env bash
# Checks the `service.type` contract.
#
# 1. the gating annotations must reference ScServiceTypes, not raw values;
# 2. every value used by an environment file must resolve through ServiceType;
# 3. the configured values must not be spelled out anywhere else.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$root"

python3 - <<'PY'
import pathlib
import re
import sys

CONSTANTS = pathlib.Path(
    "deliverable/core/src/common/message/src/main/java/com/sconnect/server/common/msg/queue/ScServiceTypes.java"
)
ALLOWED_FILES = {
    CONSTANTS.name,
    "ServiceType.java",
    "ScServiceTypesTest.java",
}

problems = []

# 1. no raw value in a condition
raw_condition = re.compile(r"\$\{service\.type:null\}'\s*==\s*'([a-z0-9-]+)'")
for path in pathlib.Path("deliverable").rglob("*.java"):
    if "/target/" in str(path):
        continue
    text = path.read_text(errors="ignore")
    for match in raw_condition.finditer(text):
        problems.append(f"{path}: raw service.type value '{match.group(1)}' (use ScServiceTypes)")

# 2. every env file value must be resolvable
declared = set(re.findall(r'String\s+([A-Z0-9_]+)\s*=\s*"([^"]*)"', CONSTANTS.read_text()))
values = {value for _, value in declared}
enum_names = set(
    re.findall(r"^\s+([A-Z0-9_]+)\(\"", pathlib.Path(
        "deliverable/core/src/common/message/src/main/java/com/sconnect/server/common/msg/queue/ServiceType.java"
    ).read_text(), re.MULTILINE)
)
for env in sorted(pathlib.Path("script/deploy/env").glob("*.env")):
    for line in env.read_text().splitlines():
        if not line.startswith("SC_SERVICE_TYPE="):
            continue
        configured = line.split("=", 1)[1].strip()
        normalised = configured.replace("-", "_").upper()
        if configured not in values and normalised not in enum_names:
            problems.append(f"{env}: SC_SERVICE_TYPE={configured} does not resolve to a ServiceType")

# 3. the values are only spelled out in the constants class
#    Two occurrences are legitimate and skipped by line:
#    - `@JsonProperty("monolith")` is the JSON contract of SystemInfo;
#    - the spring config file name (`--spring.config.name=sc-report`) is the name of
#      a yml file, not the service type.
for value in sorted(values):
    if not value:
        continue
    pattern = re.compile(r'"' + re.escape(value) + r'"')
    for path in pathlib.Path("deliverable").rglob("*.java"):
        if "/target/" in str(path) or path.name in ALLOWED_FILES:
            continue
        for number, line in enumerate(path.read_text(errors="ignore").splitlines(), 1):
            if not pattern.search(line):
                continue
            if "JsonProperty(" in line or "SPRING_CONFIG_NAME_KEY" in line:
                continue
            problems.append(f'{path}:{number}: literal "{value}" outside ScServiceTypes')

if problems:
    print(f"service types: {len(problems)} problem(s)")
    for problem in problems[:40]:
        print("  " + problem)
    sys.exit(1)

print(f"service types: {len(values)} configured values, all referenced through ScServiceTypes")
PY
