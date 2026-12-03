# connectivity

## Purpose

Protocol gateways for HTTP, MQTT, CoAP, LwM2M and SNMP, plus the MQTT client
library. The integration executor and the integration plugins live in
`core/src/integration`.

## Contents

- `src/netty-mqtt`: MQTT client library
- `src/transport/http`: HTTP gateway
- `src/transport/mqtt`: MQTT gateway
- `src/transport/coap`: CoAP gateway
- `src/transport/lwm2m`: LwM2M gateway
- `src/transport/snmp`: SNMP gateway

## Boundaries

- Authenticates devices and converts protocol payloads.
- Publishes messages to Kafka and forwards server-side commands.
- Does not access the main database directly.
- Depends only on `core` contracts.

## Development

```bash
./script/run.sh
```
