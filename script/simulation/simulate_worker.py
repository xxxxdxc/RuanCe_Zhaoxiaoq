# -*- coding: utf-8 -*-
# SPDX-FileCopyrightText: Copyright SConnect, Inc.
# SPDX-License-Identifier: BUSL-1.1
"""常驻仿真内核：一次启动，多次计算。

启动开销（导入 pandapower 约 8-11 秒）只付一次——导入发生在模块加载时，
之后每次计算约 20-50 ms。

协议（行分隔 JSON）：
  读一行  -> 输入契约 JSON
  写一行  -> 输出契约 JSON

Java 侧以 synchronized 串行调用，因此本进程不需要处理并发。
"""
from __future__ import annotations

import json
import os
import sys
import traceback

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from simulate import run  # noqa: E402  (triggers the slow pandapower import once)


def main() -> int:
    # 告诉 Java 侧"内核已就绪"，避免它在导入期间误判超时
    print(json.dumps({"ready": True}), flush=True)

    for line in sys.stdin:
        line = line.strip()
        if not line:
            continue
        try:
            spec = json.loads(line)
        except Exception as e:
            print(json.dumps({"converged": False, "error": f"invalid input json: {e}"}), flush=True)
            continue

        try:
            result = run(spec)
        except Exception as e:
            traceback.print_exc(file=sys.stderr)
            # spec 可能是 None（请求体是 JSON 的 null）。这里再取一次就会抛
            # 未捕获异常，整个内核退出，后续请求全部失败。
            result = {"case_id": (spec or {}).get("case_id"), "converged": False, "error": str(e)}

        print(json.dumps(result, ensure_ascii=False), flush=True)

    return 0


if __name__ == "__main__":
    sys.exit(main())
