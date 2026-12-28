# -*- coding: utf-8 -*-
# SPDX-License-Identifier: BUSL-1.1
"""S2 冻结测试独立复算工具（QA 独立判据，test/s2-freeze-r1）。

用途（SRS §10 / PBI-002/AC02 判据）：以「合并后全量负荷」直接驱动 pandapower
3.5.6 建网复算，输出 9 节点电压，供 simulation-load-overrides-s2.test.mjs 与
产品响应逐节点比对（≤0.5%，逐节点独立判定）。

本脚本独立于被测实现：按算例 spec 字段直接映射 pandapower 元素，不 import
产品内核代码（simulate.py / simulate_worker.py）。基线参考表（PYPOWER 5.1.21）
仅对基线负荷有效，覆盖运行的参考值一律由本脚本现场复算（SRS §10 口径）。

输入（stdin，JSON）：
    {"loads": [{"bus": 5, "p_mw": 95.0, "q_mvar": 30.0}, ...]}   # 全量 3 条负荷
参数：argv[1] = 算例 JSON 路径（ieee9_wscc.json；QA 测试树冻结副本）
输出（stdout，最后一行 JSON；诊断一律走 stderr）：
    {"converged": true, "buses": [{"id": 1, "voltage_kv": ..., "vm_pu": ..., "va_degree": ...}, ...]}
    或 {"error": "<原因>"}
运行：<venv-sim python> s2-load-recompute.py <case.json> < input.json
（venv-sim：Python 3.13.7 + pandapower 3.5.6，见 devops/sprints/S1/deployment.md）
"""
from __future__ import annotations

import json
import math
import sys


def build_and_run(case_path: str, loads: list[dict]) -> dict:
    import pandas as pd  # noqa: F401  (pandapower 依赖预检)
    import pandapower as pp

    spec = json.loads(open(case_path, encoding="utf-8").read())

    bus_vn = spec["bus_vn_kv"]
    net = pp.create_empty_network(f_hz=spec.get("f_hz", 60.0), sn_mva=spec.get("base_mva", 100.0))
    pp_buses = {}
    for bus_id, vn in bus_vn.items():
        pp_buses[int(bus_id)] = pp.create_bus(net, vn_kv=float(vn), name=f"bus_{bus_id}")

    for slack in spec.get("slack", []):
        pp.create_ext_grid(
            net, bus=pp_buses[int(slack["bus"])],
            vm_pu=float(slack.get("vm_pu", 1.0)), va_degree=float(slack.get("va_degree", 0.0)),
        )

    for gen in spec.get("generators", []):
        pp.create_gen(
            net, bus=pp_buses[int(gen["bus"])], p_mw=float(gen["p_mw"]),
            vm_pu=float(gen.get("vm_pu", 1.0)),
        )

    covered = {}
    for load in loads:
        bus = int(load["bus"])
        covered[bus] = (float(load["p_mw"]), float(load["q_mvar"]))

    for spec_load in spec.get("loads", []):
        bus = int(spec_load["bus"])
        p, q = covered.get(bus, (float(spec_load["p_mw"]), float(spec_load["q_mvar"])))
        pp.create_load(net, bus=pp_buses[bus], p_mw=p, q_mvar=q, name=f"load_{bus}")

    for line in spec.get("lines", []):
        pp.create_line_from_parameters(
            net,
            from_bus=pp_buses[int(line["from_bus"])],
            to_bus=pp_buses[int(line["to_bus"])],
            length_km=float(line.get("length_km", 1.0)),
            r_ohm_per_km=float(line.get("r_ohm_per_km", 0.0)),
            x_ohm_per_km=float(line.get("x_ohm_per_km", 0.0)),
            c_nf_per_km=float(line.get("c_nf_per_km", 0.0)),
            max_i_ka=float(line.get("max_i_ka", 0.4)),
            name=f"line_{line['from_bus']}-{line['to_bus']}",
        )

    try:
        pp.runpp(net, calculate_voltage_angles=True, init="flat")
    except Exception as exc:  # 不收敛/拓扑异常 → 业务结果口径
        return {"converged": False, "error": f"power flow failed: {exc}"}

    if not net.converged:
        return {"converged": False, "error": "power flow did not converge"}

    buses = []
    res = net.res_bus
    for bus_id, idx in sorted(pp_buses.items()):
        vm_pu = float(res.at[idx, "vm_pu"])
        va = float(res.at[idx, "va_degree"])
        vn = float(bus_vn[str(bus_id)])
        if not math.isfinite(vm_pu) or vm_pu <= 0:
            return {"converged": False, "error": f"bus {bus_id} non-physical voltage {vm_pu}"}
        buses.append({
            "id": bus_id,
            "voltage_kv": round(vn * vm_pu, 4),
            "vm_pu": round(vm_pu, 6),
            "va_degree": round(va, 4),
        })
    return {"converged": True, "buses": buses}


def main() -> int:
    try:
        payload = json.loads(sys.stdin.read())
        loads = payload.get("loads")
        if not isinstance(loads, list) or not loads:
            print(json.dumps({"error": "stdin must be {\"loads\": [...] } with at least one load"}))
            return 2
        result = build_and_run(sys.argv[1], loads)
        print(json.dumps(result, allow_nan=False))
        return 0
    except Exception as exc:  # noqa: BLE001 - 复算工具顶层兜底，错误走 stdout JSON
        print(json.dumps({"error": f"{type(exc).__name__}: {exc}"}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
