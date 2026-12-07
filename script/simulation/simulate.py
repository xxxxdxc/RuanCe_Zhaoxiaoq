# -*- coding: utf-8 -*-
# SPDX-FileCopyrightText: Copyright SConnect, Inc.
# SPDX-License-Identifier: BUSL-1.1
"""仿真计算服务（被 Java 后端以子进程方式调用）。

stdin  : 输入契约 JSON（含 f_hz / base_mva / 节点 / 线路 / 负荷 / 发电机）
stdout : 输出契约 JSON（含 converged / check_node / buses / totals）
stderr : 诊断信息（不影响解析）

约束：
  * 只输出一个 JSON 对象到 stdout，不要打印其他内容；
  * 频率必须取输入契约的 f_hz，绝不使用任何默认值（50 Hz 会算错）；
  * 不收敛或输入非法时，输出 converged=false + error，不输出伪造电压。
"""
from __future__ import annotations

import json
import math
import platform
import sys
import time
import traceback

import pandapower as pp

ALGORITHM = "nr"


def build_network(spec: dict):
    """按输入契约重建网络。frequency 与基准容量都取自契约。"""
    f_hz = spec["f_hz"]
    net = pp.create_empty_network(f_hz=float(f_hz), sn_mva=float(spec["base_mva"]))

    idx = {}
    for bus_id_str, vn_kv in spec["bus_vn_kv"].items():
        bus_id = int(bus_id_str)
        idx[bus_id] = pp.create_bus(net, vn_kv=float(vn_kv), name=str(bus_id))

    for s in spec.get("slack") or []:
        pp.create_ext_grid(
            net,
            bus=idx[int(s["bus"])],
            vm_pu=float(s["vm_pu"]),
            va_degree=float(s.get("va_degree", 0.0)),
        )

    for g in spec.get("generators") or []:
        pp.create_gen(
            net,
            bus=idx[int(g["bus"])],
            p_mw=float(g["p_mw"]),
            vm_pu=float(g["vm_pu"]),
        )

    for l in spec.get("loads") or []:
        pp.create_load(
            net,
            bus=idx[int(l["bus"])],
            p_mw=float(l["p_mw"]),
            q_mvar=float(l["q_mvar"]),
        )

    for ln in spec.get("lines") or []:
        pp.create_line_from_parameters(
            net,
            from_bus=idx[int(ln["from_bus"])],
            to_bus=idx[int(ln["to_bus"])],
            length_km=float(ln["length_km"]),
            r_ohm_per_km=float(ln["r_ohm_per_km"]),
            x_ohm_per_km=float(ln["x_ohm_per_km"]),
            c_nf_per_km=float(ln["c_nf_per_km"]),
            max_i_ka=float(ln["max_i_ka"]),
        )

    return net, idx


REQUIRED_KEYS = ("case_id", "base_mva", "f_hz", "check_bus_id",
                 "bus_vn_kv", "slack", "generators", "loads", "lines")


def infer_bus_types(net, idx) -> dict:
    """按元件推断 IEEE 节点类型：ext_grid 为 slack，gen 为 pv，其余为 pq。"""
    slack = {bus_id for bus_id, i in idx.items() if i in set(net.ext_grid.bus)}
    pv = {bus_id for bus_id, i in idx.items() if i in set(net.gen.bus)}
    types = {}
    for bus_id in idx:
        if bus_id in slack:
            types[bus_id] = "slack"
        elif bus_id in pv:
            types[bus_id] = "pv"
        else:
            types[bus_id] = "pq"
    return types


def verify_bus_types(net, idx, spec) -> str | None:
    """契约声明的 bus_type 必须与实际推断一致。

    pandapower 没有"设置电气节点类型"的接口——类型是由 ext_grid / gen 的存在
    推断出来的。所以 bus_type 没法直接下发，只能当成一份自检清单来核对。

    返回 None 表示一致；返回字符串表示不一致的原因。
    这里**不抛异常**：契约写错是调用方的输入问题，和"潮流不收敛"同属业务失败，
    走同一条返回路径，页面用同一套逻辑展示。异常留给"服务本身坏了"。
    """
    declared = spec.get("bus_type") or {}
    if not declared:
        return None

    actual = infer_bus_types(net, idx)
    mismatches = []
    for bus_id_str, expected in declared.items():
        if not expected:
            # 单个节点的值为空，视同没有声明——跳过而不是判成不符。
            continue
        bus_id = int(bus_id_str)
        got = actual.get(bus_id)
        if got is None:
            mismatches.append(f"bus {bus_id} declared as {expected} but does not exist")
        elif got != expected:
            mismatches.append(f"bus {bus_id} declared as {expected} but inferred as {got}")

    if mismatches:
        return "bus_type contract mismatch: " + "; ".join(mismatches)
    return None


def run(spec: dict) -> dict:
    # 必需键先查一遍。缺 loads / lines 时按空数组继续，潮流仍会收敛并返回一个
    # 看起来正常的电压——那是错的算例，不是"零负荷的算例"。所以键必须存在，
    # 值可以是空数组：写 `"loads": []` 表示确实没有负荷，不写表示契约不完整。
    missing = [k for k in REQUIRED_KEYS if k not in spec]
    if missing:
        return {
            "case_id": (spec or {}).get("case_id"),
            "converged": False,
            "error": "contract is missing required fields: " + ", ".join(missing),
        }
    # 键在、值是 null 同样要拒：`"loads": null` 会被下面的 `or []` 当成空数组，
    # 于是又变回"零负荷电网"那个静默错误。
    null_keys = [k for k in REQUIRED_KEYS if spec[k] is None]
    if null_keys:
        return {
            "case_id": spec.get("case_id"),
            "converged": False,
            "error": "contract fields must not be null: " + ", ".join(null_keys),
        }
    wrong_types = [k for k in ("loads", "lines", "slack", "generators", "bus_vn_kv")
                   if not isinstance(spec[k], (list, dict))]
    if wrong_types:
        return {
            "case_id": spec.get("case_id"),
            "converged": False,
            "error": "contract fields must be arrays or objects: " + ", ".join(wrong_types),
        }

    case_id = spec.get("case_id")
    if not case_id:
        return {
            "converged": False,
            "error": "case_id is required: the contract must identify which case it is",
        }

    # 核对哪个节点是契约的一部分，不是代码里的常量。写死默认值意味着换一个算例
    # 会静默核对错节点——那正是本模块最该避免的失败方式。
    check_bus_raw = spec.get("check_bus_id")
    if check_bus_raw is None:
        return {
            "case_id": case_id,
            "converged": False,
            "error": "check_bus_id is required: the contract must name which bus to report",
        }
    check_bus = int(check_bus_raw)

    net, idx = build_network(spec)

    bus_type_mismatch = verify_bus_types(net, idx, spec)
    if bus_type_mismatch:
        return {
            "case_id": case_id,
            "converged": False,
            "error": bus_type_mismatch,
        }

    started = time.perf_counter()
    try:
        pp.runpp(net, algorithm=ALGORITHM, calculate_voltage_angles=True, numba=False)
    except Exception as e:
        # pandapower raises instead of returning a flag when the load flow diverges,
        # so a non-converged solve has to be caught here rather than inspected after.
        return {
            "case_id": case_id,
            "converged": False,
            "error": f"power flow did not converge: {e}",
        }
    elapsed_ms = round((time.perf_counter() - started) * 1000, 2)

    if not net.converged:
        return {
            "case_id": case_id,
            "converged": False,
            "error": "power flow did not converge",
        }

    buses = []
    for bus_id in sorted(idx):
        i = idx[bus_id]
        vm_pu = float(net.res_bus.vm_pu.at[i])
        buses.append(
            {
                "id": bus_id,
                "vm_pu": round(vm_pu, 6),
                "va_degree": round(float(net.res_bus.va_degree.at[i]), 4),
                "voltage_kv": round(vm_pu * float(net.bus.vn_kv.at[i]), 4),
            }
        )

    # 任何一个节点出现 NaN 都说明算例电气上不完整（孤立节点、断线）。必须在这里
    # 拦住——json.dumps 会把它写成裸 NaN，那不是合法 JSON，Java 侧解析失败后
    # 报的是"内核没响应"，把算例问题伪装成服务问题。
    non_finite = [b["id"] for b in buses if not math.isfinite(b["vm_pu"])]
    if non_finite:
        return {
            "case_id": case_id,
            "converged": False,
            "error": "buses with non-finite voltage: " + ", ".join(str(b) for b in non_finite)
                     + "; the case is electrically incomplete",
        }

    check = next((b for b in buses if b["id"] == check_bus), None)
    if check is None:
        return {
            "case_id": case_id,
            "converged": False,
            "error": f"check bus {check_bus} not found in case",
        }

    # NaN 不是合法 JSON。潮流算出 NaN（孤立节点、断线）时必须在这里拦住，
    # 否则 json.dumps 会送出 "NaN" 字面量，Java 侧解析失败，表现成"内核没响应"
    # 而不是"算例有问题"。
    if not math.isfinite(check["vm_pu"]):
        return {
            "case_id": case_id,
            "converged": False,
            "error": f"bus {check_bus} voltage is not a finite number; "
                     "the case is electrically incomplete",
        }

    p_gen = float(net.res_ext_grid.p_mw.sum() + net.res_gen.p_mw.sum())
    q_gen = float(net.res_ext_grid.q_mvar.sum() + net.res_gen.q_mvar.sum())

    return {
        "case_id": case_id,
        "tool": f"pandapower {pp.__version__}",
        "python": platform.python_version(),
        "algorithm": ALGORITHM,
        "base_mva": float(net.sn_mva),
        "f_hz": float(net.f_hz),
        "converged": True,
        "check_node": {
            "bus_id": check_bus,
            "voltage_kv": check["voltage_kv"],
            "vm_pu": check["vm_pu"],
            "unit": "kV",
        },
        "buses": buses,
        "totals": {
            "p_gen_mw": round(p_gen, 4),
            "p_load_mw": round(float(net.load.p_mw.sum()), 4),
            "p_loss_mw": round(float(net.res_line.pl_mw.sum()), 4),
            "q_gen_mvar": round(q_gen, 4),
            "q_load_mvar": round(float(net.load.q_mvar.sum()), 4),
        },
        "performance": {"runs": 1, "runtime_ms_each": [elapsed_ms], "runtime_ms_avg": elapsed_ms},
    }


def main() -> int:
    try:
        raw = sys.stdin.read()
        spec = json.loads(raw)
        if not isinstance(spec, dict):
            print(json.dumps({"converged": False,
                              "error": "request body must be a JSON object"}))
            return 0
    except Exception as e:
        print(json.dumps({"converged": False, "error": f"invalid input json: {e}"}))
        return 0

    try:
        result = run(spec)
    except Exception as e:
        traceback.print_exc(file=sys.stderr)
        print(json.dumps({"case_id": spec.get("case_id"), "converged": False, "error": str(e)}))
        return 0

    print(json.dumps(result, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
