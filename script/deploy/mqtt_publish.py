#!/usr/bin/env python3
"""Minimal MQTT 3.1.1 publisher used by the deploy smoke test.

The transport processes expose no HTTP endpoint, so the only way to prove that
the MQTT listeners are alive is to publish a message. Hosts on this stack do not
always have mosquitto clients or pip, therefore this is a dependency free
implementation of CONNECT plus a QoS 0 PUBLISH.

    script/deploy/mqtt_publish.py localhost 1883 <access-token> \
        v1/devices/me/telemetry '{"temperature": 42}'
"""
import socket
import struct
import sys


def enc_str(value: str) -> bytes:
    raw = value.encode()
    return struct.pack("!H", len(raw)) + raw


def remaining_length(length: int) -> bytes:
    out = bytearray()
    while True:
        digit = length % 128
        length //= 128
        if length:
            out.append(digit | 0x80)
        else:
            out.append(digit)
            return bytes(out)


def connect_packet(client_id: str, username: str) -> bytes:
    # protocol name, level 4, username flag | clean session, keepalive 60
    variable = enc_str("MQTT") + bytes([4, 0x82]) + struct.pack("!H", 60)
    body = variable + enc_str(client_id) + enc_str(username)
    return bytes([0x10]) + remaining_length(len(body)) + body


def publish_packet(topic: str, payload: str) -> bytes:
    body = enc_str(topic) + payload.encode()
    return bytes([0x30]) + remaining_length(len(body)) + body


def main() -> int:
    if len(sys.argv) != 6:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    host, port, token, topic, payload = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4], sys.argv[5]
    with socket.create_connection((host, port), timeout=10) as sock:
        sock.sendall(connect_packet("sc-smoke", token))
        connack = sock.recv(4)
        if len(connack) < 4 or connack[0] != 0x20 or connack[3] != 0:
            print(f"connect failed: {connack.hex()}", file=sys.stderr)
            return 1
        sock.sendall(publish_packet(topic, payload))
        sock.settimeout(2)
        try:
            sock.recv(4)
        except socket.timeout:
            pass
        sock.sendall(bytes([0xE0, 0x00]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
