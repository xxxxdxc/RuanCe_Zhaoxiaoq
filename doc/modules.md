# Modules

## Folder rules

Every module contains:

```text
config/    external runtime configuration templates
doc/       module documentation
script/    run.sh, run.ps1, build, package, deploy
src/       production source code
test/      all test code, test scripts, fixtures
```

Optional folders:

- `web/` for `webconsole` and `edgeruntime`
- `connectivity/` for drivers, connections, and plugin adapters

`src/test` does not exist. All tests live under `test/`.

## Module responsibilities

### core

- entity management
- telemetry and attribute storage
- rule engine
- query service
- database migration
- background workers: `scriptrunner`, `gitrunner`, `reportbuilder`, `reportrenderer`
- integration executor and integration plugins (`core/src/integration`)

`core/src` is a Maven reactor. The module list mirrors the merged upstream tree; the old `service` aggregator was removed because its children now live directly under `core/src`:

```text
common  dao  rule-engine  edgequery  integration
application  rest-client  monitoring  migrator  report
```

### connectivity

- `netty-mqtt`: MQTT client library
- `transport/http`, `transport/mqtt`, `transport/coap`, `transport/lwm2m`,
  `transport/snmp`: protocol gateways

`connectivity/src` is a Maven reactor on top of the `core` artifacts:

```text
netty-mqtt   transport/{http,mqtt,coap,lwm2m,snmp}
```

Build it after `core` has been installed into the local repository. For a clean
tree use `script/build-source.sh` (see `doc/build-from-source.md`); by hand:

```bash
cd deliverable/core/src && mvn -Dmaven.test.skip=true -Dpkg.package.phase=none install
cd deliverable/connectivity/src && mvn -Dmaven.test.skip=true -Dpkg.package.phase=none package
```

### webconsole

- Vue 3 source
- web server configuration and static assets under `web/`

### edgeruntime

- local database
- offline event queue
- local rule engine and alarms
- cloud synchronization
- on-site drivers under `connectivity/`
- local console under `web/`

`edgeruntime/src` is its own reactor and reuses the `core` artifacts:

```text
common/{data,edge-api}   dao   application
```

Current state: the whole reactor compiles and packages:

```bash
cd deliverable/edgeruntime/src && mvn -o -DskipTests package
# -> application/target/sc-edge-<version>-boot.jar (executable Spring Boot jar)
```

The cloud-event support that used to live in a forked `common/queue`,
`common/message`, and `common/proto` was backported into `core` instead: the
`CloudEventMsgProto`, `CloudNotificationMsgProto`, and `ToCloudEventMsg` queue
messages, `CloudEventService`, the cloud-event provider API, the `CloudEvent`
proto mappers in `ProtoUtils`, and the uplink de-duplication helper in
`EdgeMsgConstructorUtils`. The edge keeps only its own runtime pieces
(`CloudEventSourcingListener`, gRPC uplink senders, edge cloud processors).

OS packages (`deb`/`rpm`) and the Docker image modules are not part of the
deliverable: they depended on the upstream Gradle packaging scripts, so the
build produces the executable boot jar only.

### productservices

Intentionally empty. The update adapter and the planned marketplace adapter were
dropped; IoT Hub and AI remain in `core`. See `deliverable/productservices/doc/overview.md`.

## Independence

Each module can be built, tested, packaged, and deployed independently:

```bash
cd deliverable/core
./script/build.sh
./test/run.sh
./script/package.sh
```

No module may import source files from another module. Cross-module use goes through versioned artifacts or APIs.
