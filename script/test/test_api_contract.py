#!/usr/bin/env python3
"""Project-level contract tests for the console API surface.

Three things have to stay true for the console to work against this core:

1. every call a console module makes is served by a controller, with that verb;
2. every path declared in the generated client (`api/generated/paths.ts`) is served too,
   because that file is what the compiler trusts;
3. no module has slipped back to a hand-written `requestClient` call with a string path,
   which is how a route can drift out of the document without anyone noticing.

The checks reuse the same parsers as `script/check/endpoints.sh`, but they report a test
per route instead of one summary line, so a failure names the call.
"""

import pathlib
import re
import sys
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "script/check"))

import endpoints  # noqa: E402  (path set up above)

CONSOLE_API = ROOT / "deliverable/webconsole/src/apps/console/src/api/console"
GENERATED_PATHS = ROOT / "deliverable/webconsole/src/apps/console/src/api/generated/paths.ts"


def generated_routes():
    """(method, path) pairs declared in paths.ts, in file order."""
    text = GENERATED_PATHS.read_text(encoding="utf-8")
    routes = []
    current = None
    for line in text.splitlines():
        match = re.match(r'^  "(/api[^"]*)": \{$', line)
        if match:
            current = match.group(1)
            continue
        method = re.match(r"^    (get|put|post|delete|patch|head|options): \{$", line)
        if method and current:
            routes.append((method.group(1), current))
    return routes


class ConsoleCallContract(unittest.TestCase):
    """Every call the console makes is served by this core."""

    @classmethod
    def setUpClass(cls):
        cls.routes = endpoints.core_routes()
        cls.calls = endpoints.console_calls()
        cls.allowlist = endpoints.load_allowlist()

    def test_the_console_makes_calls(self):
        # A parser that finds nothing would make every other assertion pass silently.
        self.assertGreater(len(self.calls), 200, "the console call scan found too few calls")

    def test_the_allowlist_is_empty(self):
        entries = {key for key in self.allowlist if not key.startswith("#")}
        self.assertEqual(
            set(), entries,
            "every console call is served now; remove these lines instead of keeping them "
            "as a permanent excuse")

    def test_every_call_is_served_with_its_verb(self):
        failures = []
        for call, verb, where in self.calls:
            candidates = [call] if endpoints.has_api_prefix(call) else [call, "/api" + call]
            hits = [
                route
                for candidate in candidates
                for route in self.routes
                if endpoints.matches(candidate, route[0])
            ]
            if not hits:
                failures.append(f"{where}: no controller serves {call}")
                continue
            if not any(verb == "*" or verb in verbs or "*" in verbs for _path, verbs, _cls in hits):
                served = sorted({v for _path, verbs, _cls in hits for v in verbs})
                failures.append(f"{where}: {verb.upper()} {call} is not served (only {', '.join(served)})")
        self.assertEqual([], failures, "\n".join(failures))


UNDOCUMENTED = ROOT / "script/test/undocumented-routes.txt"
GENERATED_EXCEPTIONS = ROOT / "script/test/generated-exceptions.txt"


def read_list(path):
    """The non-comment lines of a list file."""
    entries = []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        entries.append(line)
    return entries


def read_exceptions(path):
    """`<verb|*> <path> | reason` lines as (verb, path) pairs."""
    entries = []
    for line in read_list(path):
        head = line.split("|", 1)[0].strip()
        verb, _, route = head.partition(" ")
        entries.append((verb.lower(), route.strip()))
    return entries


class GeneratedClientContract(unittest.TestCase):
    """The declarations the TypeScript build trusts point at real endpoints, and the
    endpoints that are deliberately not declared stay accounted for."""

    @classmethod
    def setUpClass(cls):
        cls.routes = endpoints.core_routes()
        cls.generated = generated_routes()
        cls.exceptions = read_exceptions(GENERATED_EXCEPTIONS)

    def test_the_generated_client_declares_operations(self):
        self.assertGreater(len(self.generated), 500, "paths.ts is unexpectedly small")

    def test_every_generated_path_is_served(self):
        failures = []
        for method, path in self.generated:
            served = any(
                method in verbs and endpoints.matches(path, route)
                for route, verbs, _cls in self.routes
            )
            if served:
                continue
            exempt = any(
                (verb == "*" or verb == method) and endpoints.matches(path, route)
                for verb, route in self.exceptions
            )
            if not exempt:
                failures.append(f"{method.upper()} {path}")
        self.assertEqual(
            [], failures,
            "the generated client declares routes this core does not serve; either serve them, "
            "regenerate the client, or record them in generated-exceptions.txt:\n"
            + "\n".join(failures))

    def test_the_generated_exceptions_are_still_needed(self):
        stale = []
        for verb, path in self.exceptions:
            if verb == "*":
                continue
            still_missing = not any(
                verb in verbs and endpoints.matches(path, route)
                for route, verbs, _cls in self.routes
            )
            if not still_missing:
                stale.append(f"{verb.upper()} {path}")
        self.assertEqual(
            [], stale,
            "these documented routes are served by a controller again, so their exception "
            "entry is obsolete: " + ", ".join(stale))

    def test_every_served_route_is_documented_or_recorded(self):
        # Placeholders are compared segment by segment, so a renamed path parameter is not
        # a difference; a renamed segment is.
        declared = {path for _method, path in self.generated}
        recorded = {line for line in read_list(UNDOCUMENTED)}
        ours = {route for route, _verbs, _cls in self.routes if route.startswith("/api/")}
        missing = sorted(ours - declared - recorded)
        self.assertEqual(
            [], missing,
            "controllers serve these routes but neither the document nor "
            "undocumented-routes.txt mentions them (document the endpoint, or add it with a "
            "reason):\n" + "\n".join(missing))

    def test_the_undocumented_list_has_no_stale_entries(self):
        declared = {path for _method, path in self.generated}
        stale = sorted({line for line in read_list(UNDOCUMENTED)} & declared)
        self.assertEqual(
            [], stale,
            "these routes are in the document now, so they are no longer undocumented: "
            + ", ".join(stale))


class ModuleContract(unittest.TestCase):
    """Console modules go through the typed helpers only."""

    def test_no_module_calls_request_client_directly(self):
        offenders = []
        for path in sorted(CONSOLE_API.glob("*.ts")):
            text = path.read_text(encoding="utf-8")
            if re.search(r"requestClient\s*\.\s*(get|post|put|delete|patch)\s*\(", text):
                offenders.append(path.name)
        self.assertEqual(
            [], offenders,
            "these modules bypass the typed client, so their paths are not checked by the "
            "compiler: " + ", ".join(offenders))

    def test_every_module_that_calls_the_api_imports_a_helper(self):
        failures = []
        for path in sorted(CONSOLE_API.glob("*.ts")):
            text = path.read_text(encoding="utf-8")
            if "apiCall(" not in text and "apiDownload(" not in text and "apiMultipart(" not in text:
                continue
            if "#/api/generated/client" not in text:
                failures.append(path.name)
        self.assertEqual([], failures, "missing the client import: " + ", ".join(failures))


if __name__ == "__main__":
    unittest.main(verbosity=2)
