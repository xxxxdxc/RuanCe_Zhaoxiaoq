#!/usr/bin/env python3
"""Generate typed API declarations from the running server's OpenAPI document.

The console used to declare every request by hand, which is how a renamed field
or a removed endpoint could stay wrong for weeks: nothing compared the client to
the server. This script reads `/v3/api-docs` (springdoc, OpenAPI 3.1) and writes

  deliverable/webconsole/src/apps/console/src/api/generated/schema.d.ts
  deliverable/webconsole/src/apps/console/src/api/generated/paths.ts

`src/api/generated/client.ts` is the hand-written *runtime* (it reuses the
existing `requestClient`, so authentication, base URL and error handling are
unchanged); the generator owns only the declarations it can reproduce exactly.

Usage:
  script/gen/openapi-client.py                      # fetch from the running core
  script/gen/openapi-client.py --spec /tmp/openapi.json
  script/gen/openapi-client.py --check               # exit 1 when the files are stale
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "deliverable/webconsole/src/apps/console/src/api/generated"
DEFAULT_URL = "http://localhost:8080/v3/api-docs"
HTTP_METHODS = ("get", "put", "post", "delete", "patch", "head", "options")

# Names that cannot be used as TypeScript identifiers, or that shadow keywords.
KEYWORDS = {
    "any",
    "boolean",
    "break",
    "class",
    "const",
    "continue",
    "default",
    "delete",
    "do",
    "else",
    "enum",
    "export",
    "extends",
    "false",
    "finally",
    "for",
    "function",
    "if",
    "import",
    "in",
    "instanceof",
    "interface",
    "let",
    "new",
    "null",
    "number",
    "object",
    "return",
    "string",
    "super",
    "switch",
    "symbol",
    "this",
    "throw",
    "true",
    "try",
    "type",
    "typeof",
    "undefined",
    "unknown",
    "var",
    "void",
    "while",
    "with",
    "yield",
}


def ident(name: str) -> str:
    cleaned = re.sub(r"[^0-9A-Za-z_$]", "_", name)
    if not cleaned or cleaned[0].isdigit():
        cleaned = f"_{cleaned}"
    if cleaned in KEYWORDS:
        cleaned = f"{cleaned}_"
    return cleaned


def prop_key(name: str) -> str:
    """A key of an object type, which may keep its exact name.

    Path and query parameter names are property keys, and so are schema
    properties: `type` or `delete` are perfectly legal there. Renaming them (as
    `ident` does for declared variables) would break the call, because the
    runtime fills `{type}` from the argument object by its exact name.
    """
    return name if re.fullmatch(r"[A-Za-z_$][\w$]*", name) else json.dumps(name)


class Generator:
    def __init__(self, spec: dict, *, max_depth: int = 3) -> None:
        self.spec = spec
        self.schemas: dict[str, dict] = spec.get("components", {}).get("schemas", {})
        self.parameters: dict[str, dict] = spec.get("components", {}).get("parameters", {})
        self.max_depth = max_depth
        self.name_map = {name: ident(name) for name in self.schemas}
        self.used: set[str] = set()

    # ---- type mapping -------------------------------------------------

    def ref_name(self, ref: str) -> str:
        raw = ref.split("/")[-1]
        return self.name_map.get(raw, ident(raw))

    def type_of(self, schema: dict | None, depth: int = 0) -> str:
        if not schema:
            return "unknown"
        if "const" in schema:
            value = schema["const"]
            return "null" if value is None else json.dumps(value)
        if schema.get("enum"):
            values = [json.dumps(v) if not isinstance(v, bool) else str(v).lower() for v in schema["enum"] if v is not None]
            nullable = any(v is None for v in schema["enum"])
            union = " | ".join(values) if values else "never"
            return f"{union} | null" if nullable else union

        if "$ref" in schema:
            return self.ref_name(schema["$ref"])

        for key, joiner in (("oneOf", " | "), ("anyOf", " | "), ("allOf", " & ")):
            if schema.get(key):
                parts = [self.type_of(item, depth + 1) for item in schema[key]]
                return joiner.join(dict.fromkeys(parts))

        raw_type = schema.get("type")
        types = raw_type if isinstance(raw_type, list) else [raw_type] if raw_type else []
        nullable = "null" in types or schema.get("nullable") is True
        types = [t for t in types if t != "null"]

        if "array" in types:
            item = self.type_of(schema.get("items"), depth + 1)
            result = f"{item}[]" if not item.endswith("| null") else f"({item})[]"
        elif "object" in types or "properties" in schema:
            result = self.object_type(schema, depth)
        elif "integer" in types or "number" in types:
            result = "number"
        elif "boolean" in types:
            result = "boolean"
        elif "string" in types:
            result = "string"
        elif "file" in types or schema.get("format") in ("binary", "byte"):
            result = "Blob"
        else:
            result = "unknown"

        if nullable and result != "unknown":
            return f"{result} | null" if "|" not in result else f"({result}) | null"
        return result

    def object_type(self, schema: dict, depth: int) -> str:
        props = schema.get("properties") or {}
        if not props:
            extra = schema.get("additionalProperties")
            if isinstance(extra, dict):
                return f"Record<string, {self.type_of(extra, depth + 1)}>"
            return "Record<string, unknown>"
        if depth >= self.max_depth:
            return "Record<string, unknown>"
        required = set(schema.get("required") or [])
        parts = []
        for name, prop in props.items():
            optional = "" if name in required else "?"
            parts.append(
                f"{prop_key(name)}{optional}: {self.type_of(prop, depth + 1)}"
            )
        return "{ " + "; ".join(parts) + " }"

    # ---- output -------------------------------------------------------

    def schema_file(self) -> str:
        lines = [
            "/* eslint-disable */",
            "// Generated by script/gen/openapi-client.py. Do not edit.",
            "// Source: OpenAPI " + self.spec.get("openapi", "?") + " from /v3/api-docs",
            "",
        ]
        for name, schema in self.schemas.items():
            ts_name = self.name_map[name]
            doc = schema.get("description") or ""
            if doc:
                lines.append(self.doc_comment(doc))
            plain_object = (
                schema.get("properties")
                and not any(key in schema for key in ("allOf", "anyOf", "oneOf", "$ref", "enum"))
            )
            if plain_object:
                lines.extend(self.interface(ts_name, schema))
            else:
                lines.append(f"export type {ts_name} = {self.type_of(schema)};")
            lines.append("")
        return "\n".join(lines).rstrip() + "\n"

    def interface(self, ts_name: str, schema: dict) -> list[str]:
        required = set(schema.get("required") or [])
        props = schema.get("properties") or {}
        if not props:
            extra = schema.get("additionalProperties")
            inner = self.type_of(extra) if isinstance(extra, dict) else "unknown"
            return [f"export type {ts_name} = Record<string, {inner}>;"]
        out = [f"export interface {ts_name} {{"]
        for name, prop in props.items():
            optional = "" if name in required else "?"
            if isinstance(prop, dict) and prop.get("description"):
                out.append(self.doc_comment(prop["description"], indent="  "))
            out.append(f"  {prop_key(name)}{optional}: {self.type_of(prop)};")
        out.append("}")
        return out

    @staticmethod
    def doc_comment(text: str, indent: str = "") -> str:
        body = text.replace("*/", "* /").strip()
        if len(body) > 300:
            body = body[:297] + "..."
        return f"{indent}/** {body} */"

    def param_type(self, param: dict) -> str:
        if "$ref" in param:
            target = param["$ref"].split("/")[-1]
            param = self.parameters.get(target, {})
        return self.type_of(param.get("schema") or {})

    def paths_file(self) -> str:
        paths = self.spec.get("paths", {})
        blocks: list[str] = []
        counts = {"operations": 0}

        for path, item in sorted(paths.items()):
            common = item.get("parameters") or []
            ops: list[str] = []
            for method in HTTP_METHODS:
                op = item.get(method)
                if not op:
                    continue
                counts["operations"] += 1
                params = list(common) + list(op.get("parameters") or [])
                path_params, query_params = [], []
                for param in params:
                    resolved = param
                    if "$ref" in param:
                        resolved = self.parameters.get(param["$ref"].split("/")[-1], {})
                    ts_type = self.param_type(param)
                    required = param.get("required") or resolved.get("required")
                    name = prop_key(param.get("name", "unnamed"))
                    entry = (
                        f"{name}"
                        f"{'' if required or resolved.get('in') == 'path' else '?'}"
                        f": {ts_type}"
                    )
                    if (resolved.get("in") or param.get("in")) == "path":
                        path_params.append(entry)
                    elif (resolved.get("in") or param.get("in")) == "query":
                        query_params.append(entry)
                body_type = None
                request_body = op.get("requestBody") or {}
                if "$ref" in request_body:
                    request_body = self.resolve_request_body(request_body["$ref"])
                content = (request_body.get("content") or {})
                for media in ("application/json", "application/*+json"):
                    if media in content and "schema" in content[media]:
                        body_type = self.type_of(content[media]["schema"])
                        break
                if body_type is None:
                    for media, media_body in content.items():
                        if "schema" in media_body:
                            body_type = self.type_of(media_body["schema"])
                            break
                response_type, binary = self.response_type(op)
                fields = [f"      operationId: {json.dumps(op.get('operationId') or f'{method}_{path}')};"]
                if path_params:
                    fields.append("      params: { " + "; ".join(path_params) + " };")
                if query_params:
                    fields.append("      query?: { " + "; ".join(query_params) + " };")
                if body_type:
                    required_body = "?" if not request_body.get("required") else ""
                    fields.append(f"      body{required_body}: {body_type};")
                fields.append(f"      response: {response_type};")
                if binary:
                    fields.append("      binary: true;")
                summary = (op.get("summary") or "").replace("*/", "* /")
                ops.append(f"    /** {summary} */\n    {method}: {{\n" + "\n".join(fields) + "\n    };")
            if ops:
                blocks.append(f"  {json.dumps(path)}: {{\n" + "\n".join(ops) + "\n  };")

        header = [
            "/* eslint-disable */",
            "// Generated by script/gen/openapi-client.py. Do not edit.",
            f"// {len(paths)} paths, {counts['operations']} operations.",
            "",
        ]
        body = [
            "/** Every path the server publishes, with the typed shape of each operation. */",
            "export interface OpenApiPaths {",
            "\n".join(blocks),
            "}",
            "",
            "export type OpenApiPath = keyof OpenApiPaths;",
            "export type OpenApiMethod =",
            "  | 'delete'",
            "  | 'get'",
            "  | 'head'",
            "  | 'options'",
            "  | 'patch'",
            "  | 'post'",
            "  | 'put';",
            "",
        ]
        body_text = "\n".join(body)
        code_only = re.sub(r"/\*.*?\*/", "", body_text, flags=re.S)
        schema_names = set(self.name_map.values())
        used = sorted(n for n in set(re.findall(r"\b[A-Za-z_$][\w$]*\b", code_only)) if n in schema_names)
        if used:
            header.append(f"import type {{ {', '.join(used)} }} from './schema';")
            header.append("")
        return "\n".join(header + [body_text])

    def resolve_request_body(self, ref: str) -> dict:
        name = ref.split("/")[-1]
        return self.spec.get("components", {}).get("requestBodies", {}).get(name, {})

    def response_type(self, op: dict) -> tuple[str, bool]:
        responses = op.get("responses") or {}
        for code in ("200", "201", "202", "default"):
            response = responses.get(code)
            if not response:
                continue
            if "$ref" in response:
                response = self.spec.get("components", {}).get("responses", {}).get(response["$ref"].split("/")[-1], {})
            content = response.get("content") or {}
            if "application/json" in content and content["application/json"].get("schema"):
                schema = content["application/json"]["schema"]
                if schema.get("format") == "binary":
                    return "Blob", True
                return self.type_of(schema), False
            for media, media_body in content.items():
                schema = media_body.get("schema")
                if not schema:
                    continue
                if schema.get("format") == "binary" or media.startswith("application/octet-stream"):
                    return "Blob", True
                return self.type_of(schema), False
            # An operation that declares a content type without a schema returns nothing the
            # console can use, and `void` lets the module keep its `Promise<void>` signature.
            return "void", False
        return "void", False



# The typed helpers take the method first and the path second, so the same scan can
# verify them after a module moves off `requestClient`.
TYPED_CALL_RE = re.compile(
    r"api(?:Call|Download|Multipart)\(\s*'(?P<method>get|put|post|delete|patch)'\s*,\s*'(?P<path>/api[^']*)'"
)
CALL_RE = re.compile(
    r"requestClient\.(?P<method>get|post|put|delete|patch)(?:<.*?>)?\(\s*(?P<quote>['\"`])(?P<path>.*?)(?P=quote)",
    re.S,
)
IFACE_RE = re.compile(r"export (?:async )?function ([A-Za-z0-9_]+)")
PLACEHOLDER_RE = re.compile(r"\{([^}]+)\}")
ALLOWLIST_FILE = ROOT / "script/check/endpoints-allowlist.txt"


def allowlisted_routes() -> set:
    """Routes the endpoint check already records as missing features."""
    allowed = set()
    if not ALLOWLIST_FILE.exists():
        return allowed
    for line in ALLOWLIST_FILE.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        key = line.partition("|")[0].strip()
        # `DELETE /api/x/{}` becomes `/x/{x}` so it compares with a call site.
        key = re.sub(r"^(get|post|put|delete|patch)\s+", "", key, flags=re.I)
        # The console paths carry no `/api` prefix; normalise() keeps it, so drop it.
        key = re.sub(r"^/api(?=/|$)", "", key)
        # `{}` and `{name}` are the same wildcard as the `${...}` of a call site.
        key = re.sub(r"\{[^}]*\}", "{x}", key)
        allowed.add(normalise(key))
    return allowed


def normalise(api_path: str) -> str:
    """Compare paths by shape: drop `/api`, the query string and placeholder names."""
    path = api_path.split("?", 1)[0]
    path = re.sub(r"\$\{[^}]+\}", "{x}", path)
    path = PLACEHOLDER_RE.sub("{x}", path)
    return re.sub(r"^/api(?=/|$)", "", path)


def module_report(spec: dict) -> tuple:
    """Document which hand-written modules still call the API and how they compare.

    Returns the markdown and the undocumented calls that no allowlist entry covers:
    those are the ones `--check` must fail on.
    """
    api_dir = ROOT / "deliverable/webconsole/src/apps/console/src/api/console"
    spec_routes: dict[str, set[str]] = {}
    for path, item in spec.get("paths", {}).items():
        spec_routes.setdefault(normalise(path), set()).update(
            method for method in HTTP_METHODS if method in item
        )

    allowed_routes = allowlisted_routes()
    rows = []
    undocumented: list[str] = []
    recorded_gaps: list[str] = []
    method_gaps: list[str] = []
    uncheckable: list[str] = []
    for module in sorted(api_dir.glob("*.ts")):
        text = module.read_text(encoding="utf-8")
        calls = [
            (match.group("method"), match.group("path"), "legacy")
            for match in CALL_RE.finditer(text)
        ] + [
            (match.group("method"), match.group("path"), "typed")
            for match in TYPED_CALL_RE.finditer(text)
        ]
        if not calls:
            continue
        matched = 0
        typed_calls = sum(1 for call in calls if call[2] == "typed")
        for method, raw, _kind in calls:
            route = normalise(raw)
            methods = spec_routes.get(route)
            if methods and method in methods:
                matched += 1
            elif raw.lstrip("/").startswith("${"):
                uncheckable.append(f"`{module.name}`: {method.upper()} {raw} (base URL comes from a helper)")
            elif methods:
                method_gaps.append(f"`{module.name}`: {method.upper()} {raw} (the document only lists {', '.join(sorted(methods)).upper()})")
            elif route in allowed_routes:
                recorded_gaps.append(f"`{module.name}`: {method.upper()} {raw}")
            else:
                undocumented.append(f"`{module.name}`: {method.upper()} {raw}")
        rows.append(
            {
                "name": module.name,
                "calls": len(calls),
                "matched": matched,
                "typed": typed_calls,
                "migrated": "#/api/generated/client" in text,
            }
        )

    total_calls = sum(row["calls"] for row in rows)
    lines = [
        "# Generated API client",
        "",
        "`src/api/generated/schema.d.ts` and `src/api/generated/paths.ts` are generated from the",
        "server's OpenAPI document. `src/api/generated/client.ts` is the hand-written typed runtime",
        "(it reuses `requestClient`, so authentication, the `/api` base URL and error handling stay",
        "unchanged). Regenerate after any backend controller change:",
        "",
        "```bash",
        "script/gen/openapi-client.sh                 # fetch /v3/api-docs, rewrite the files",
        "script/gen/openapi-client.sh --report        # rewrite this document from the module scan",
        "script/check/openapi.sh                      # fail when the generated files are stale",
        "```",
        "",
        f"The document describes {len(spec.get('paths', {}))} paths and "
        f"{sum(len(methods) for methods in spec_routes.values())} operations.",
        "",
        "## Hand-written modules",
        "",
        "A module that still calls `requestClient` directly is compared here statically: the literal",
        "path and method of every call must appear in the document. This is stricter than",
        "`script/check/endpoints.sh`, which only proves that *some* handler serves the path.",
        "",
        "| Module | Calls | Typed | Path and method in the document | Uses generated client |",
        "| --- | --- | --- | --- | --- |",
    ]
    for row in rows:
        lines.append(
            f"| `{row['name']}` | {row['calls']} | {row['typed']} | {row['matched']} | "
            f"{'yes' if row['migrated'] else 'no'} |"
        )
    lines.append("")
    lines.append(
        f"Total: {len(rows)} modules, {total_calls} calls "
        f"({sum(row['typed'] for row in rows)} through the typed helpers), "
        f"{sum(row['matched'] for row in rows)} described by the document."
    )
    lines.append("")

    def bucket(title: str, entries: list[str], explanation: list[str]) -> None:
        lines.append(f"## {title}")
        lines.append("")
        lines.extend(explanation)
        lines.append("")
        if entries:
            lines.extend(f"- {entry}" for entry in entries)
        else:
            lines.append("_None._")
        lines.append("")

    bucket(
        "Calls the document does not describe",
        undocumented,
        [
            "The path is absent from `/v3/api-docs`. Two causes exist and the document cannot tell",
            "them apart: the handler is annotated `@Hidden` (or sits on a controller springdoc skips),",
            "or the console calls a route nobody serves. `script/check/endpoints.sh` answers that",
            "question, because it reads the Spring mappings instead of the published document.",
            "",
            "This is why both checks exist: this one catches *method* drift, the endpoints check",
            "catches routes that were never wired.",
        ],
    )
    bucket(
        "Calls to recorded feature gaps",
        recorded_gaps,
        [
            "The console calls these routes, the core does not serve them, and",
            "`script/check/endpoints-allowlist.txt` records each one with a reason.",
            "They are missing features rather than drift: the console buttons exist for",
            "flows the trimmed core never had (customer assignment, make-public,",
            "dashboard-to-customer). Removing such a line from the allowlist means the",
            "route was implemented or the caller is gone.",
        ],
    )
    bucket(
        "Paths described with another method",
        method_gaps,
        [
            "springdoc publishes one operation per path and method, so controllers that distinguish",
            "handlers by query parameters (for example `@GetMapping(value = \"/relations/info\", params =",
            "{\"fromId\", \"fromType\"})`) collapse into a single entry and the others disappear from the",
            "document. A gap here is a documentation bug on the server, not automatically a console",
            "bug — confirm against the controller before changing the call.",
        ],
    )
    bucket(
        "Calls that cannot be checked statically",
        uncheckable,
        [
            "The path is built from a helper (`entityUrl(entityId)`), so there is no literal to compare.",
            "Migrating the module to `apiCall` with a declared path removes this blind spot.",
        ],
    )

    backlog = [row for row in rows if not row["migrated"]]
    lines.extend(["## Migration backlog", ""])
    if backlog:
        lines.extend(
            [
                "Migrating a module replaces `requestClient.<method>('...')` with `apiCall(...)` and drops the",
                "local interfaces in favour of the generated ones. Fewest calls first, so each step stays a",
                "small reviewable change.",
                "",
                "| Module | Calls |",
                "| --- | --- |",
            ]
        )
        for row in sorted(backlog, key=lambda item: (item["calls"], item["name"])):
            lines.append(f"| `{row['name']}` | {row['calls']} |")
    else:
        lines.append(
            "Every module calls the typed helpers, so no call site can name a path or a method the "
            "document does not contain. A new module starts here again: add it with `requestClient` and "
            "this section lists it until it migrates."
        )
    lines.append("")
    lines.extend(
        [
            "",
            "### How to migrate one module",
            "",
            "1. Find the operation in `src/api/generated/paths.ts` (`operationId` is the controller method name).",
            "2. Replace the call: `apiCall('get', '/api/alarm/{alarmId}', { params: { alarmId } })`.",
            "3. Re-export the generated type the page needs (`export type AlarmInfo = ...`) and delete the local copy.",
            "4. `pnpm exec vue-tsc --noEmit` lists every place that assumed the old shape.",
            "5. Re-run `script/gen/openapi-client.sh --report`; the module leaves this table.",
            "",
        ]
    )
    return "\n".join(lines), undocumented


def load_spec(args: argparse.Namespace) -> tuple[dict, str]:
    if args.spec:
        raw = Path(args.spec).read_bytes()
    else:
        token = args.token or (Path(args.token_file).read_text().strip() if Path(args.token_file).exists() else "")
        request = urllib.request.Request(args.url)
        if token:
            request.add_header("X-Authorization", f"Bearer {token}")
        with urllib.request.urlopen(request, timeout=120) as response:  # noqa: S310
            raw = response.read()
    digest = hashlib.sha256(raw).hexdigest()
    return json.loads(raw), digest


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default=os.environ.get("SC_OPENAPI_URL", DEFAULT_URL))
    parser.add_argument("--token", default=os.environ.get("SC_TOKEN"))
    parser.add_argument("--token-file", default="/tmp/tok4")
    parser.add_argument("--spec", help="Read a saved document instead of fetching it")
    parser.add_argument("--out", default=str(OUT_DIR))
    parser.add_argument("--check", action="store_true", help="Fail when the generated files are stale")
    parser.add_argument("--report", action="store_true", help="Write doc/api-client.md from the module scan")
    args = parser.parse_args()

    try:
        spec, digest = load_spec(args)
    except Exception as error:  # noqa: BLE001 - a missing server must not break `script/check`
        print(f"openapi: cannot read the document ({error})")
        print("openapi: start the core service and log in, then re-run with --token/--token-file")
        return 2 if args.check else 1

    generator = Generator(spec)
    report_path = ROOT / "doc/api-client.md"
    report_text, undocumented = module_report(spec)
    if args.report:
        report_path.write_text(report_text, encoding="utf-8")
        print(f"openapi: wrote {report_path.relative_to(ROOT)}")
        return 0
    schema_text = generator.schema_file()
    paths_text = generator.paths_file()
    banner = f"// spec sha256: {digest}\n"
    schema_text = banner + schema_text
    paths_text = banner + paths_text

    out = Path(args.out)
    targets = {"schema.d.ts": schema_text, "paths.ts": paths_text}
    stale = []
    for name, text in targets.items():
        target = out / name
        if not target.exists() or target.read_text(encoding="utf-8") != text:
            stale.append(name)
    if not report_path.exists() or report_path.read_text(encoding="utf-8") != report_text:
        stale.append(f"../doc/api-client.md")

    if args.check:
        problems = list(stale)
        if undocumented:
            problems.append(
                f"{len(undocumented)} console call(s) the document does not describe and no "
                "allowlist entry covers"
            )
            for entry in undocumented:
                print(f"  {entry}")
        if problems:
            print(f"openapi: {'; '.join(problems)} (run script/gen/openapi-client.sh)")
            return 1
        print(f"openapi: generated client up to date ({len(spec.get('paths', {}))} paths)")
        return 0

    out.mkdir(parents=True, exist_ok=True)
    for name, text in targets.items():
        (out / name).write_text(text, encoding="utf-8")
    print(
        f"openapi: wrote {', '.join(targets)} from {len(spec.get('paths', {}))} paths "
        f"and {len(spec.get('components', {}).get('schemas', {}))} schemas (sha256 {digest[:12]})"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
