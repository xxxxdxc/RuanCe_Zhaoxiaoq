# SConnect — application image (one image, one boot jar per container).
#
# Build context is the repository root, and the jars must already exist:
#
#   ./script/build.sh                       # or: mvn -f deliverable/core/src/pom.xml package
#   docker build -f script/deploy/image/app.Dockerfile -t sconnect/app:local .
#
# Each container picks its module with `command:` in script/deploy/app.yml, which
# keeps 11 processes on one image instead of 11 near-identical ones. Building the
# reactor inside the image was rejected on purpose: it re-downloads the whole
# dependency tree and turns a 10-second image build into a 15-minute one.

ARG JRE_IMAGE=eclipse-temurin:21-jre
FROM ${JRE_IMAGE}

ENV LANG=C.UTF-8 \
    TZ=Asia/Shanghai \
    JAVA_TOOL_OPTIONS="-XX:+UseZGC -XX:+ExitOnOutOfMemoryError"

WORKDIR /app

COPY deliverable/core/src/application/target/*-boot.jar          /app/jars/core.jar
COPY deliverable/core/src/integration/executor/target/*-boot.jar /app/jars/integration-executor.jar
COPY deliverable/core/src/report/target/*-boot.jar               /app/jars/report.jar
COPY deliverable/edgeruntime/src/application/target/*-boot.jar   /app/jars/edge.jar
COPY deliverable/connectivity/src/transport/http/target/*-boot.jar  /app/jars/transport-http.jar
COPY deliverable/connectivity/src/transport/mqtt/target/*-boot.jar  /app/jars/transport-mqtt.jar
COPY deliverable/connectivity/src/transport/coap/target/*-boot.jar  /app/jars/transport-coap.jar
COPY deliverable/connectivity/src/transport/lwm2m/target/*-boot.jar /app/jars/transport-lwm2m.jar
COPY deliverable/connectivity/src/transport/snmp/target/*-boot.jar  /app/jars/transport-snmp.jar

# Data directory used by the installer (`--install.data_dir`) when a container
# initialises an empty database.
COPY deliverable/core/src/application/src/main/data /app/data

CMD ["java", "-jar", "/app/jars/core.jar"]
