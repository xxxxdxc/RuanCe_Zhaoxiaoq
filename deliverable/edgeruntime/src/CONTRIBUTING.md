# Contributing

Thanks for your interest in contributing to SConnect Edge.

## Reporting bugs and requesting features

Use GitHub Issues for bug reports and feature requests: open Edge-specific issues in
[sconnect-edge](https://github.com/sconnect/sconnect-edge/issues), and issues that also
affect the SConnect server, or concern the server side of the cloud connection, in
[sconnect](https://github.com/sconnect/sconnect/issues). Search existing issues first to
avoid duplicates.

## Reporting security vulnerabilities

Do **not** open a public issue for a security vulnerability. Follow the process in
[security.md](./security.md) instead.

## Prerequisites

- JDK 25
- Maven (a recent 3.9.x release)
- Docker, for the tests that use [Testcontainers](https://www.testcontainers.org/)

The UI is built in the separate `webconsole` module; this reactor does not run a
Node.js build.

To run Edge end to end you also need a SConnect server to connect it to: a local
SConnect build, or a SConnect Cloud account.

## Repository layout

This is a three-module Maven reactor that consumes the `core` artifacts of the
deliverable:

| Module        | Contents |
|---------------|----------|
| `common`      | Edge API wrapper (`edge-api`) |
| `dao`         | Edge persistence layer (SQL DAOs, entity services) |
| `application` | The edge application, including synchronization with the server |

The web console is not part of this reactor; the UI lives in the `webconsole`
module. Cloud-event, queue, and proto types are not forked here any more - they
come from `core`.

## Building

Install `core` first, then package the edge reactor:

```bash
cd deliverable/core/src && mvn -DskipTests -Dpkg.skip=true install
cd deliverable/edgeruntime/src && mvn -DskipTests package
```

`package` produces the executable Spring Boot jar
`application/target/sc-edge-<version>-boot.jar`.

No OS package (`deb`/`rpm`) or Windows ZIP is produced: those artifacts came from
the upstream Gradle packaging scripts and are not part of the deliverable. Use
`-Dpkg.skip=true` to skip the boot jar when you only need compilation:

```bash
mvn -DskipTests -Dpkg.skip=true test-compile
```

Every source file carries the SPDX header
(`SPDX-FileCopyrightText` + `SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1`).
There is no license formatting plugin; keep the two header lines when you add a
file.

## Running tests

For a single module, scope the build with `-pl`/`-am` instead of rebuilding the whole reactor:

```bash
mvn -pl <module> -am -DskipTests -Dpkg.skip=true test-compile
```

To run the full backend test suite in parallel with bounded memory usage:

```bash
export MAVEN_OPTS="-Xmx1024m"
export NODE_OPTIONS="--max_old_space_size=4096"
export SUREFIRE_JAVA_OPTS="-Xmx1200m -Xss256k -XX:+ExitOnOutOfMemoryError"

# Compile and install all modules, skipping packaging artifacts not needed for tests
mvn clean install -T6 -DskipTests -Dpkg.skip=true

mvn test -pl='!application,!dao' -T4
mvn test -pl dao -Dparallel=packages -DforkCount=4

mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.controller.**'      -DforkCount=6 -Dparallel=classes  -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.edge.**'            -DforkCount=4 -Dparallel=packages -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.service.**'         -DforkCount=6 -Dparallel=packages -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.transport.mqtt.**'  -DforkCount=6 -Dparallel=classes  -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.transport.coap.**'  -DforkCount=6 -Dparallel=classes  -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='!**/nosql/**,com.sconnect.server.transport.lwm2m.**' -DforkCount=6 -Dparallel=packages -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
mvn test -pl application -Dtest='**/*TestSuite.java'                                     -DforkCount=4 -Dparallel=classes  -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5

# the rest of the application tests
mvn test -pl application -Dtest='
!**/nosql/**,
!com.sconnect.server.controller.**,
!com.sconnect.server.edge.**,
!com.sconnect.server.service.**,
!com.sconnect.server.transport.mqtt.**,
!com.sconnect.server.transport.coap.**,
!com.sconnect.server.transport.lwm2m.**,
!**/*TestSuite.java
' -DforkCount=6 -Dparallel=packages -Dsurefire.rerunFailingTestsCount=2 -Dsurefire.failOnFlakeCount=5
```

None of this is required for a small, focused change — scope your `mvn test` to the module and
package you touched. This is here for running the full suite quickly when you need to.

### Testcontainers and the Docker API version

Several `dao` and `application` tests start real databases and brokers via Testcontainers. If
they fail to start with an "unsupported Docker API version" error, your Docker Engine's API is
newer than what the Testcontainers version in this repo expects. Work around it by pinning a
minimum API version in Docker's daemon config (`/etc/docker/daemon.json`, or via Docker Desktop's
UI on macOS) and restarting Docker:

```json
{
  "min-api-version": "1.32"
}
```

If Testcontainers can't find Docker at all, try removing its cached properties file so it gets
recreated on the next run:

```bash
rm ~/.testcontainers.properties
```

## Submitting changes

Open a pull request against `master`. Fill out the pull request template, and make sure:

- New or changed behavior has test coverage.
- New files carry the SPDX header lines. Do not add your own copyright or author
  lines to file headers.
- The change builds cleanly: `mvn -pl <module> -am -DskipTests -Dpkg.skip=true test-compile` at minimum for the modules you touched.
- You have signed the Contributor License Agreement (see below).

### Pull request titles

The release notes are generated from pull request titles, word for word. Write the title for the
people who read them — users and customers, not reviewers:

- **Describe the change in behavior, as a user sees it.** Name the feature or screen and what now
  works differently. Leave out class names, exceptions, library versions and other internals a
  user can't relate to; they belong in the description.
- **Use the past tense, starting with a verb** such as `Fixed`, `Added`, `Updated`, `Improved`,
  `Removed`, `Renamed` or `Made`. Not `Fix`, `Add` or `Update`.
- **Leave out code-scope prefixes and suffixes** such as `fix(ui):`, ticket keys or branch names
  (`(lts-4.3)`). A product-area prefix a user recognizes is fine, followed by the verb:
  `IoT Hub: added filtering of the catalogue by the creator's verification status`.

The section an entry appears under (`UI`, `Bug: UI`, `Edge`, …) comes from the pull request's
labels, not its title, so don't repeat the area or the change type in the title. Changes users
don't see — CI, build, a second backport of the same fix — get the `Ignore for release` label
and stay out of the release notes. For anything else, such as docs or refactoring, decide
whether users would want to read about it in the release notes, and add the label if not.

| Instead of                                                     | Write                                                                                          |
|----------------------------------------------------------------|------------------------------------------------------------------------------------------------|
| `fix(ui): update moment-timezone to 0.6.5 (tzdata 2026e)`      | `Updated UI time zone data to reflect 2026 daylight saving time changes in Canada, Morocco and Moldova` |
| `Warn that updating a solution template recreates everything it installed` | `Added a warning that updating a solution template recreates everything it installed` |
| `Fix empty Provisioning step when navigating the device install wizard via the stepper header` | `Fixed empty Provisioning step when navigating the device install wizard via the stepper header` |

## Contributor License Agreement

Before we can merge your pull request, you need to sign the SConnect
[Contributor License Agreement](https://cla-assistant.io/sconnect/sconnect-edge) (CLA). On your
first pull request a bot posts a link: sign in with GitHub and accept the agreement. You sign once,
and it covers all your contributions to this repository, including those made before you signed.

You keep the copyright in your contributions. The CLA grants SConnect, Inc. a license to use and
distribute them, including under this project's license (see [LICENSE](./LICENSE)) and under
commercial licenses.

If you contribute on behalf of your employer, your employer may need to sign the Corporate CLA
instead. Contact info@sconnect.io.
