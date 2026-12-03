# Contributing

This repository is a from-scratch product that keeps a functional-parity relationship
with upstream ThingsBoard PE 4.4.1. Most of the risk here is not "does it compile" but
"did an edit silently change behaviour we cannot see". The rules below exist to make
that visible in review.

`doc/parity.md` is the scoreboard: every feature is listed with its state (`done`,
`part`, `none`) and known gaps. Adding or fixing a feature means updating that file in
the same commit.

## The three hard rules

### 1. A rename-only commit must not change behaviour

A commit whose subject says `rename` may only do two things:

- rename a symbol, file, table, column or property **semantically** (the new name says
  what the old name meant), updating every reference;
- consolidate duplicated literals into one named constant.

It may **not** also reorder fields, change a default, drop a `null` check, tighten a
type or "clean up while I am here". Those belong in a separate `rewrite` or `trim`
commit, because a reviewer cannot diff them apart from the rename.

Machine checks:

```bash
script/check/naming.sh        # no upstream product names left in sources or docs
script/check/service-types.sh # service.type values live in ScServiceTypes only
```

`script/check/service-types.sh` is the model for this rule: the eleven `service.type`
values used to be string literals in 91 places; they are now constants in
`ScServiceTypes`, and the check fails if a new literal appears. A rename that changes
behaviour would have shown up as a changed value, not just a moved one.

### 2. A trim must delete the configuration and the build references in the same change

Removing a module, endpoint, queue, widget or process means removing **all** of:

- the source and its `pom.xml` module entry (and any `<dependency>` on it);
- its `service.type` value and every `SC_SERVICE_TYPE` in `script/deploy/env/*.env`;
- its port in `doc/operations.md` and `script/deploy/run.sh`;
- its rows in `doc/parity.md`.

Half-trims are what break deployments: the process still starts, the queue still
declares itself, and the failure appears as a timeout somewhere else.

Machine checks:

```bash
script/check/service-types.sh # every configured service.type resolves to a constant
script/check/scripts.sh       # no script calls a command or file that no longer exists
```

### 3. A rewrite must ship a scenario that proves it

A `rewrite` (porting an upstream class by hand, replacing an executor, re-deriving a
query) is only reviewable with a repeatable proof. Add a scenario to
`script/deploy/scenarios.py` and call it from the smoke run:

```bash
script/deploy/smoke.sh --scenario=<yours>
```

A scenario is stronger than a unit test here, because the parts that broke in practice
were integration-shaped: a queue without consumers, a `remote` flag that left an
integration unstarted, a JSON script node that dropped every message. Each of those is
covered by one of `dashboard`, `alarm`, `rulechain`, `integrations`, `edge`, and each
fails loudly when the behaviour regresses.

If a scenario cannot be written yet, the feature stays `part` in `doc/parity.md` with
the missing piece spelled out.

### 4. A change ships the test that would have caught it

Scenarios need the whole stack, so they are not what a quick iteration runs. Every
change also lands in the offline suites that need no server:

```bash
script/test/run.sh            # module tests, API contracts, upstream parity, UI wiring
```

- a defect or a rule in a module → a JUnit test next to the code, registered in
  `script/test/run.sh`;
- a route, a client call, a served-but-undocumented endpoint → `api` already covers it;
  record a deliberate exception in the list file instead of loosening the check;
- a capability that exists upstream → `parity` covers it, and a gap gets a line with the
  decision behind it;
- a page → handler, import and translation wiring is checked automatically; add a
  browser test in `script/test/ui/` when the behaviour itself is what matters.

`script/test/README.md` describes each suite and how to add to it.

## Commit classes

Put the class in the subject:

| Subject prefix | Allowed content |
| --- | --- |
| `rename:` | semantic renames and constant consolidation only |
| `trim:` | removal of sources plus every configuration and build reference |
| `rewrite:` | ported upstream behaviour, plus a scenario that proves it |
| `feat:` | new behaviour of our own, with its page or endpoint |
| `fix:` | a defect, with the scenario or check that catches it next time |
| `docs:` | documentation and generated documents only |
| `check:` | a new or changed check script |

## Checks to run before opening a pull request

```bash
script/check/naming.sh
script/check/scripts.sh
script/check/service-types.sh
script/check/endpoints.sh
script/check/widgets.sh --check
script/check/openapi.sh
script/test/run.sh
cd deliverable/webconsole/src/apps/console && pnpm exec vue-tsc --noEmit
script/deploy/smoke.sh --scenario=<the one your change touches>
```

`script/check/openapi.sh` skips itself when the server is not reachable; everything else
is offline.

## Generated files

Never edit these by hand; regenerate and commit the result:

| File | Generator |
| --- | --- |
| `deliverable/webconsole/src/apps/console/src/api/generated/schema.d.ts` | `script/gen/openapi-client.sh` |
| `deliverable/webconsole/src/apps/console/src/api/generated/paths.ts` | `script/gen/openapi-client.sh` |
| `doc/api-client.md` | `script/gen/openapi-client.sh --report` |
| `doc/widgets.md` | `script/check/widgets.sh --write` |
| `doc/upstream-diff.md` | `script/check/upstream-diff.sh --write` |

The API declarations are generated from the running server's OpenAPI document, so a
backend change that renames a field or removes a path shows up as a console build error
instead of an empty table in production.

## Documentation duties

| File | When to update |
| --- | --- |
| `doc/parity.md` | any feature state change, with the gap you did not close |
| `doc/changelog.md` | every user-visible change, newest first |
| `doc/operations.md` | ports, processes, memory budget, contract checks |
| `doc/widgets.md` | via `script/check/widgets.sh --write` |
| `doc/api-client.md` | via `script/gen/openapi-client.sh --report` |

`doc/parity.md` also carries the list of known defects with their reproduction. A
defect that is documented but not fixed is honest; a defect that is not documented reads
as a feature that works.
