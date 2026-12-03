# Upstream baseline

This product is a re-implementation of ThingsBoard 4.4.1 PE, not a fork that can be
diffed line by line: the `msa/` directory was dissolved, the Angular console was
rewritten and the installer packaging was dropped. Every defect found so far fell
into one of three classes, and each class has a different audit method:

| Class | What changes | How to audit |
| --- | --- | --- |
| rename | class and package names, brand strings | must be a no-op: only symbol renames, with the literal/constant checks in `script/check/` |
| trim | subsystems that no longer exist (`msa/js-executor`, `msa/black-box-tests`, `packaging/`, the Angular `web-ui`) | the deleted capability must have an owner or be an explicit gap; `script/check/upstream-diff.sh` lists what disappeared |
| rewrite | the Vue console, the local JS engine, the process launcher | behaviour has to be re-derived from the REST/queue contract and pinned by a scenario script |

## Where the upstream services went

| Upstream (`msa/`) | Here | State |
| --- | --- | --- |
| `tb-node` | `core/src/application` (+ `common`, `dao`, `rule-engine`, `edgequery`, `report`, `monitoring` inside `core/src`) | kept, as modules of one reactor |
| `js-executor` (Node) | none; `js.evaluator=local` runs the Nashorn sandbox in-process | removed, capability rebuilt locally (`atob`, `btoa`, `decodeToString`) |
| `web-report` | `core/src/report` | kept |
| `vc-executor` | none | removed, no owner yet |
| `web-ui` (Angular) | `deliverable/webconsole` (Vue 3 + Vben) | rewritten |
| `black-box-tests` | none | removed, no owner yet |
| `packaging/` (deb, rpm, zip, install scripts, docker) | `script/deploy` (`compose.yml`, `run.sh`, env files) | replaced |

## Behaviour-relevant file classes

These are the files where a rename or a trim changes behaviour without a compile
error. They are the audit scope of the diff script:

- `**/controller/*.java` and `**/*Controller.java` — REST surface;
- `**/service/**/*.java` — entity lifecycle, conversions, routing;
- `core/src/rule-engine/**` — node registry and node behaviour;
- `core/src/common/integration/**` — integrations, converters, RPC;
- `core/src/common/queue/**` — topics, service types, partitioning;
- `**/src/main/resources/*.yml` — defaults, property names, topic prefixes;
- `deliverable/connectivity/**` and `deliverable/edgeruntime/**` — process wiring.

## Running the audit

The script needs a local checkout of upstream 4.4.1 (the build machine has no
network access to github.com, so it is not fetched automatically):

```bash
SC_UPSTREAM_DIR=/path/to/thingsboard-4.4.1 script/check/upstream-diff.sh
# or, with the upstream history in this repository:
git remote add upstream https://github.com/thingsboard/thingsboard
git fetch --depth=1 upstream refs/tags/v4.4.1:refs/heads/upstream/4.4.1
script/check/upstream-diff.sh
```

It reports, per behaviour-relevant class:

1. upstream files with no counterpart here (capabilities that disappeared — each
   one needs an owner or a line in `doc/parity.md`);
2. files whose normalised content differs (`Tb`→`Sc`, `thingsboard`→`sconnect`,
   `TB_`→`SC_`), sorted by change size, which is the review queue for renames
   that were not no-ops.

## Divergences known today

Recorded when they were found, with the class they belong to:

| Finding | Class | Where |
| --- | --- | --- |
| `@ConditionalOnExpression("'${service.type:null}'=='sc-integration-executor'")` next to an enum that wanted `SC_INTEGRATION_EXECUTOR` | rename | `core/src/common/queue/.../ScIntegrationExecutorComponent.java`, 90 more literals |
| `gradle-maven-plugin` and `packaging/java/filters/*` were still referenced after the installer was dropped | trim | `core/src/integration/executor/pom.xml` |
| converter scripts assume the Node globals (`atob`, `btoa`, `decodeToString`) | trim + rewrite | `core/src/common/script/script-api/.../NashornJsInvokeService.java` |
| the console called `/api/tenant/deviceInfos`, which this core never exposed | rewrite | `DeviceController` |
| `EntityType` in the console lacked `CONVERTER` / `INTEGRATION` | rewrite | `webconsole/.../enums/entity-type.ts` |
| dashboard widgets were subscribed but never re-rendered (raw object instead of the reactive proxy) | rewrite | `webconsole/.../dashboard/viewer/widgets/*` |
| `POST /api/integration` accepted `remote=true`, leaving an integration that never starts | upstream design, exposed by the rewrite | `IntegrationController` |
