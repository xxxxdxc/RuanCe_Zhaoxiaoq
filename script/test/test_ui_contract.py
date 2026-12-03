#!/usr/bin/env python3
"""Project-level tests for the human interface, without a browser.

A single-page application can fail in ways that the TypeScript build does not catch: a
button whose handler was renamed, a route that points at a moved page, an import of an
API function that no longer exists, a translation key the operator sees as a raw path.
Those are wiring mistakes, and they are exactly the ones this repository has shipped
before.

The tests parse the single-file components and the router, so they need no dev server, no
backend and no Node dependencies beyond the sources themselves. Anything that requires a
rendered page lives in `script/test/ui/` (Playwright, optional).
"""

import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "deliverable/webconsole/src/apps/console/src"
VIEWS = SRC / "views/console"
ROUTES = SRC / "router/routes/modules"
LOCALES = SRC / "locales/langs/en_US"

SCRIPT_RE = re.compile(r"<script[^>]*setup[^>]*>(.*?)</script>", re.DOTALL)
TEMPLATE_RE = re.compile(r"<template>(.*?)</template>", re.DOTALL)
# Only a bare `handler` or `handler(args)` counts: the value has to be a single identifier
# or call, so inline expressions such as `@click="() => emit('x')"` and `@x="emit('x')"`
# are skipped instead of being read as a handler name.
HANDLER_RE = re.compile(r'@[\w:.-]+="([A-Za-z_$][\w$]*)(?:\([^"]*\))?\s*"')
FUNCTION_RE = re.compile(r"(?:^|\n)\s*(?:async\s+)?function\s+([A-Za-z_$][\w$]*)")
CONST_FN_RE = re.compile(r"(?:^|\n)\s*(?:const|let)\s+([A-Za-z_$][\w$]*)\s*=\s*(?:async\s*)?\(")
IMPORT_NAMED_RE = re.compile(r"import\s+(?:(\w+)\s*,)?\s*\{([^}]*)\}\s+from\s+'([^']+)'")
IMPORT_DEFAULT_RE = re.compile(r"^import\s+(\w+)\s+from\s+'([^']+)'", re.MULTILINE)
TRANSLATION_RE = re.compile(r"""\$t\(\s*'([\w.]+)'""")


def components():
    return sorted(VIEWS.rglob("*.vue"))


def script_of(path):
    match = SCRIPT_RE.search(path.read_text(encoding="utf-8", errors="ignore"))
    return match.group(1) if match else ""


def template_of(path):
    match = TEMPLATE_RE.search(path.read_text(encoding="utf-8", errors="ignore"))
    return match.group(1) if match else ""


def defined_names(script):
    """Everything the template may call: functions, consts, destructured bindings, imports."""
    names = set(FUNCTION_RE.findall(script))
    # `const x = ...`, `const x = () => ...`, `const emit = defineEmits<...>()`
    names |= set(re.findall(r"(?:^|\n)\s*(?:const|let|var)\s+([A-Za-z_$][\w$]*)\s*=", script))
    # `const [registerTable, { reload }] = useTable(...)`
    for destructuring in re.findall(r"(?:^|\n)\s*(?:const|let|var)\s*[\[{]([^=\n]*)[\]}]\s*=", script):
        names |= set(re.findall(r"([A-Za-z_$][\w$]*)", destructuring))
    for named, default, _module in IMPORT_NAMED_RE.findall(script):
        for part in named.split(","):
            part = part.strip()
            if part:
                names.add(part.split(" as ")[-1].strip())
        if default.strip():
            names.add(default.strip())
    return names


def resolve_module(specifier):
    """'#/api/console/report' -> the file behind it, or None."""
    if specifier.startswith("#/"):
        return SRC / (specifier[2:] + ".ts")
    return None


def exported_names(path):
    text = path.read_text(encoding="utf-8", errors="ignore")
    names = set(re.findall(r"export\s+(?:async\s+)?function\s+([A-Za-z_$][\w$]*)", text))
    names |= set(re.findall(r"export\s+const\s+([A-Za-z_$][\w$]*)", text))
    names |= set(re.findall(r"export\s+(?:type|interface|enum|class)\s+([A-Za-z_$][\w$]*)", text))
    names |= set(re.findall(r"export\s*\{([^}]*)\}", text) and
                 [part.strip().split(" as ")[-1] for part in
                  re.findall(r"export\s*\{([^}]*)\}", text)[0].split(",")] if re.findall(r"export\s*\{([^}]*)\}", text) else [])
    return names


class RouterWiringTest(unittest.TestCase):
    """Every page is reachable and its route points at a file that exists."""

    def test_the_report_page_is_routed(self):
        module = ROUTES / "reports.ts"
        self.assertTrue(module.exists(), "the report route module is gone")
        text = module.read_text(encoding="utf-8")
        self.assertIn("path: '/reports'", text)
        self.assertIn("#/views/console/report/list.vue", text)

    def test_every_route_module_points_at_files_that_exist(self):
        missing = []
        for module in sorted(ROUTES.glob("*.ts")):
            text = module.read_text(encoding="utf-8")
            for target in re.findall(r"import\('(#/views/[^']+)'\)", text):
                if not (SRC / (target[2:])).exists():
                    missing.append(f"{module.name}: {target}")
        self.assertEqual([], missing, "routes that point at a missing page:\n" + "\n".join(missing))


class HandlerWiringTest(unittest.TestCase):
    """Every element that reacts to an event has a handler behind it."""

    def test_every_template_handler_is_defined(self):
        failures = []
        for component in components():
            script = script_of(component)
            if not script:
                continue
            defined = defined_names(script)
            for handler in sorted(set(HANDLER_RE.findall(template_of(component)))):
                if handler in defined:
                    continue
                failures.append(f"{component.relative_to(SRC)}: @{handler} has no handler")
        self.assertEqual([], failures, "\n".join(failures))


class ImportWiringTest(unittest.TestCase):
    """Every imported API function exists in the module that should export it."""

    def test_api_imports_resolve(self):
        failures = []
        for component in components():
            for _default, named, specifier in IMPORT_NAMED_RE.findall(script_of(component)):
                module = resolve_module(specifier)
                if module is None or not module.exists():
                    continue
                exported = exported_names(module)
                for part in named.split(","):
                    name = part.strip().split(" as ")[-1].strip()
                    if not name or name.startswith("type "):
                        continue
                    if name not in exported:
                        failures.append(
                            f"{component.relative_to(SRC)}: imports {name} from {specifier}, "
                            f"which does not export it")
        self.assertEqual([], failures, "\n".join(failures))

    def test_the_report_page_uses_the_scheduler_api(self):
        # The scheduling UI is the newest wiring; a rename on either side breaks the page
        # without breaking the build.
        text = (VIEWS / "report/list.vue").read_text(encoding="utf-8")
        for name in ("saveSchedulerEvent", "getScheduledReports", "setSchedulerEventEnabled",
                     "deleteSchedulerEvent", "timerSchedule", "describeSchedule"):
            self.assertIn(name, text, f"the report page no longer uses {name}")
        module = SRC / "api/console/scheduler-event.ts"
        exported = exported_names(module)
        for name in ("saveSchedulerEvent", "getScheduledReports", "setSchedulerEventEnabled",
                     "deleteSchedulerEvent", "timerSchedule", "describeSchedule"):
            self.assertIn(name, exported, f"scheduler-event.ts no longer exports {name}")


class TranslationWiringTest(unittest.TestCase):
    """A key the page asks for is a key the operator actually gets."""

    @classmethod
    def setUpClass(cls):
        cls.catalog = set()
        for path in LOCALES.glob("*.json"):
            try:
                data = json.loads(path.read_text(encoding="utf-8"))
            except json.JSONDecodeError:
                continue
            cls._collect(data, path.stem, cls.catalog)

    @classmethod
    def _collect(cls, node, prefix, into):
        if isinstance(node, dict):
            for key, value in node.items():
                cls._collect(value, f"{prefix}.{key}", into)
        else:
            into.add(prefix)

    def test_translations_exist_for_every_key_the_console_uses(self):
        # `console.*` keys are the shared namespace; a missing one renders as the key
        # itself, which is how a page ends up showing "console.menu.report".
        missing = {}
        for component in components():
            keys = TRANSLATION_RE.findall(script_of(component)) + TRANSLATION_RE.findall(
                template_of(component))
            for key in keys:
                if not key.startswith("console."):
                    continue
                # The catalog is keyed by file: `langs/en_US/console.json` is mounted under
                # the `console` namespace, so the full key is what to look for.
                if key in self.catalog:
                    continue
                missing.setdefault(key, []).append(str(component.relative_to(SRC)))
        self.assertEqual(
            {}, missing,
            "translation keys without an en_US entry:\n"
            + "\n".join(f"{key}: {', '.join(paths)}" for key, paths in missing.items()))


if __name__ == "__main__":
    unittest.main(verbosity=2)
