#!/usr/bin/env python3
"""Checks that every path the console calls is served by the core.

The console is a rewrite, so nothing keeps its API layer in sync with the
controllers: a typo or a missing endpoint only shows up when someone opens that
page (that is how `/api/tenant/deviceInfos` was found). This script compares the
two sides mechanically.

It reads the Spring mapping annotations (class and method level, including the
shared constants) and the `requestClient` calls of the console, then matches the
two segment by segment where `{var}` and `${...}` are wildcards.

Exit code 1 when a call has no route, so the failure names the exact call site.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
CORE = ROOT / "deliverable/core/src/application/src/main/java/com/sconnect/server"
CONSOLE = ROOT / "deliverable/webconsole/src/apps/console/src"

# Calls that are known to be unserved; every entry needs a reason and a line in
# doc/parity.md, otherwise it is just a silenced bug.
ALLOWLIST_FILE = ROOT / "script/check/endpoints-allowlist.txt"


def load_allowlist() -> dict:
    allowed = {}
    if not ALLOWLIST_FILE.exists():
        return allowed
    for line in ALLOWLIST_FILE.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        key, _, reason = line.partition("|")
        allowed[key.strip().lower()] = reason.strip()
    return allowed

MAPPING = re.compile(
    r"@(Get|Post|Put|Delete|Patch|Request)Mapping\s*(?:\(([^)]*)\))?", re.DOTALL
)
CLASS_DECLARATION = re.compile(r"(?:public\s+)?(?:final\s+|abstract\s+)?class\s+\w+")
STRING = re.compile(r'"([^"]*)"')
CONSTANT = re.compile(r"[A-Za-z0-9_]*UrlConstants\.[A-Z0-9_]+|\b[A-Z][A-Z0-9_]*_URL(_PREFIX)?\b")


TOKEN = re.compile(r'"((?:[^"\\]|\\.)*)"|([A-Za-z_][A-Za-z0-9_.]*)')


def load_constants() -> dict:
    """Collects `String NAME = <expr>;` declarations so mappings can be expanded."""
    values = {}
    sources = [
        ROOT / "deliverable/core/src/application/src/main/java",
        ROOT / "deliverable/core/src/common/data/src/main/java",
    ]
    for source in sources:
        for path in source.rglob("*.java"):
            text = path.read_text(errors="ignore")
            for name, expr in re.findall(
                r'static\s+final\s+String\s+([A-Z0-9_]+)\s*=\s*([^;]+);', text
            ):
                values.setdefault(name, expr.strip())
    return values


def resolve(expr: str, constants: dict, depth: int = 0) -> str:
    """Expands literals and string constants inside a mapping annotation argument."""
    if depth > 6:
        return ""
    out = []
    for literal, identifier in TOKEN.findall(expr):
        if literal:
            out.append(literal)
        elif identifier:
            name = identifier.split(".")[-1]
            declaration = constants.get(name)
            if declaration is not None:
                out.append(resolve(declaration, constants, depth + 1))
    return "".join(out)


REQUEST_METHOD = re.compile(r"RequestMethod\.([A-Z]+)")


def mapping_verbs(kind: str, args: str) -> set:
    """HTTP verbs of one mapping; `*` when the annotation does not pin them."""
    if kind != "Request":
        return {kind.lower()}
    verbs = {match.group(1).lower() for match in REQUEST_METHOD.finditer(args)}
    return verbs or {"*"}


def normalise(path: str) -> str:
    path = re.sub(r"/+", "/", path)
    if not path.startswith("/"):
        path = "/" + path
    return path.rstrip("/") or "/"


def class_prefix(text: str, constants: dict) -> str:
    """Prefix of the controller: the last @RequestMapping before the class body."""
    declaration = CLASS_DECLARATION.search(text)
    if not declaration:
        return ""
    head = text[: declaration.start()]
    position = head.rfind("@RequestMapping")
    if position == -1:
        return ""
    opening = head.find("(", position)
    if opening == -1:
        return ""
    depth = 0
    for index in range(opening, len(head)):
        char = head[index]
        if char == "(":
            depth += 1
        elif char == ")":
            depth -= 1
            if depth == 0:
                return resolve(head[opening + 1 : index], constants)
    return ""


def core_routes(controller_dir: pathlib.Path | None = None) -> list:
    """Every route served by the controllers under `controller_dir`.

    The default is the shipped core; the parity test passes the vendored upstream tree
    so both sides are read with the same rules.
    """
    constants = load_constants()
    routes = []
    unresolved = []
    for path in (controller_dir or CORE).rglob("*Controller.java"):
        text = path.read_text(errors="ignore")
        declaration = CLASS_DECLARATION.search(text)
        body = text[declaration.end():] if declaration else text
        prefix = normalise(class_prefix(text, constants)) if class_prefix(text, constants) else ""
        for kind, args in MAPPING.findall(body):
            args = args or ""
            verbs = mapping_verbs(kind, args)
            cleaned = re.sub(r"(method|produces|consumes|params|headers)\s*=\s*(\{[^}]*\}|[^,)]+)", "", args)
            cleaned = re.sub(r"^\s*value\s*=\s*", "", cleaned).strip().strip(",").strip()
            if cleaned.startswith("{") and cleaned.endswith("}"):
                values = [part.strip() for part in cleaned[1:-1].split(",")]
            elif cleaned:
                values = [cleaned]
            else:
                # A mapping without a path, e.g. `@GetMapping` on an already
                # prefixed controller, serves the prefix itself.
                values = [""]
            for value in values:
                sub = resolve(value, constants)
                if not sub and value and kind == "Request":
                    continue
                full = normalise(prefix + ("/" + sub.strip("/") if sub else ""))
                if segments(full) and segments(full)[0].startswith("{"):
                    # The prefix of this controller did not resolve; without it the
                    # route would match anything.
                    unresolved.append(f"{path.name}: {full}")
                    continue
                routes.append((full, verbs, path.name))
    if unresolved:
        print(f"controllers with an unresolved prefix: {len(unresolved)}")
        for entry in sorted(set(unresolved))[:5]:
            print(f"  {entry}")
    return routes


def console_calls() -> list:
    calls = []
    pattern = re.compile(
        r"requestClient\s*\.\s*(get|post|put|delete|patch|request)\s*(?:<[^(]{0,200}>)?\s*\(\s*(`[^`]*`|'[^']*'|\"[^\"]*\")",
        re.DOTALL,
    )
    # `apiCall('get', '/api/...')` names the verb first and the path second; the
    # typed helpers are the only way a migrated module reaches the server.
    typed = re.compile(
        r"api(?:Call|Download|Multipart)\(\s*['\"](get|post|put|delete|patch)['\"]\s*,\s*(`[^`]*`|'[^']*'|\"[^\"]*\")",
        re.DOTALL,
    )
    for path in CONSOLE.rglob("*.ts"):
        if "node_modules" in str(path):
            continue
        text = path.read_text(errors="ignore")
        found = [(method, raw, method) for method, raw in pattern.findall(text)]
        found += [(method, raw, f"apiCall {method}") for method, raw in typed.findall(text)]
        for method, raw, label in found:
            quoted = raw[1:-1]
            quoted = re.sub(r"\$\{[^}]*\}", "{}", quoted)
            if not quoted.startswith("/"):
                continue
            # `requestClient.request(config)` carries the verb in the config object,
            # so its verb is unknown here and every verb is accepted for the path.
            verb = "*" if method == "request" else method
            calls.append((normalise(quoted), verb, f"{path.relative_to(CONSOLE)} ({label})"))
    return calls


def segments(path: str) -> list:
    return [part for part in path.split("/") if part]


def matches(call: str, route: str) -> bool:
    call_parts = segments(call)
    route_parts = segments(route)
    if len(call_parts) != len(route_parts):
        return False
    for wanted, served in zip(call_parts, route_parts):
        if wanted.startswith("{") or served.startswith("{"):
            continue
        if wanted != served:
            return False
    return True


def has_api_prefix(path: str) -> bool:
    return path == "/api" or path.startswith("/api/")


def main() -> int:
    routes = core_routes()
    calls = console_calls()
    allowlist = load_allowlist()
    missing = []
    wrong_verb = []
    allowed_hits = []
    for call, verb, where in calls:
        # The client adds the `/api` prefix, so a path like `/apiKey` is actually
        # `/api/apiKey`; a plain string prefix test would mistake it for one.
        candidates = [call] if has_api_prefix(call) else [call, "/api" + call]
        path_hits = [
            route
            for candidate in candidates
            for route in routes
            if matches(candidate, route[0])
        ]
        if path_hits:
            if any(verb == "*" or verb in verbs or "*" in verbs for _, verbs, _ in path_hits):
                continue
            served = sorted({v for _, verbs, _ in path_hits for v in verbs})
            entry = next(
                (
                    key
                    for candidate in candidates
                    for key in (f"{verb} {candidate}", candidate)
                    if key.lower() in allowlist
                ),
                None,
            )
            if entry:
                allowed_hits.append((entry, where))
                continue
            wrong_verb.append((call, verb, served, where))
            continue
        entry = next(
            (
                key
                for candidate in candidates
                for key in (f"{verb} {candidate}", candidate)
                if key.lower() in allowlist
            ),
            None,
        )
        if entry:
            allowed_hits.append((entry, where))
            continue
        missing.append((call, verb, where))

    print(f"core routes: {len(routes)}, console calls: {len(calls)}")
    if allowed_hits:
        print(f"console calls on the documented allowlist: {len(allowed_hits)}")
    if wrong_verb:
        print(f"console calls whose route exists with another method: {len(wrong_verb)}")
        for call, verb, served, where in sorted(wrong_verb):
            print(f"  {verb.upper()} {call} (controller serves {', '.join(v.upper() for v in served)})  <- {where}")
    if missing:
        print(f"console calls without a route: {len(missing)}")
        for call, verb, where in sorted(missing):
            print(f"  {verb.upper()} {call}  <- {where}")
    if missing or wrong_verb:
        return 1
    print("every console call is served by a controller, with that method")
    return 0


if __name__ == "__main__":
    sys.exit(main())
