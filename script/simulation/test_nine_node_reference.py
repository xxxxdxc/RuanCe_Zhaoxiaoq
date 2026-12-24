# -*- coding: utf-8 -*-
# SPDX-FileCopyrightText: Copyright SConnect, Inc.
# SPDX-License-Identifier: BUSL-1.1
"""S1-03 新增：九节点真实内核输出对照第二版 60 Hz PYPOWER 参考包（SC32）。

跑法（在仓库根目录）：
    <venv>/Scripts/python.exe -m pytest script/simulation -q

参考值取自第二版 60 Hz 算例包 outputs/reference_pypower.json（PYPOWER 5.1.21），
四位小数仅用于本文件逐项核对；0.5% 的误差阈值在未再舍入的内核值上计算。
这些用例在基线 d769175 上应通过：内核已返回 buses，这不是本轮的失败点。
"""
from __future__ import annotations

import json
import math
from decimal import Decimal
from pathlib import Path

import pytest

from simulate import run

ROOT = Path(__file__).resolve().parent.parent.parent
CASE_PATH = (
    ROOT
    / "deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json"
)

REFERENCE_KV = {
    1: 345.0,
    2: 345.0,
    3: 345.0,
    4: 340.5174,
    5: 336.5379,
    6: 346.1645,
    7: 340.0475,
    8: 343.6839,
    9: 330.3793,
}
REFERENCE_VM_PU = {
    1: 1.0,
    2: 1.0,
    3: 1.0,
    4: 0.987007,
    5: 0.975472,
    6: 1.003375,
    7: 0.985645,
    8: 0.996185,
    9: 0.957621,
}
TOLERANCE_PCT = 0.5


@pytest.fixture(scope="module")
def result() -> dict:
    spec = json.loads(CASE_PATH.read_text(encoding="utf-8"))
    return run(spec)


def test_default_case_is_fixed_60hz_bus5(result):
    spec = json.loads(CASE_PATH.read_text(encoding="utf-8"))
    assert spec["f_hz"] == 60.0
    assert spec["check_bus_id"] == 5
    assert result["f_hz"] == 60.0
    assert result["converged"] is True


@pytest.mark.parametrize("bus_id", range(1, 10))
def test_each_bus_voltage_within_tolerance_of_reference(result, bus_id):
    by_id = {bus["id"]: bus for bus in result["buses"]}
    assert set(by_id) == set(range(1, 10))
    bus = by_id[bus_id]
    reference = REFERENCE_KV[bus_id]
    error_pct = abs(bus["voltage_kv"] - reference) / reference * 100
    assert error_pct <= TOLERANCE_PCT, (
        f"Bus {bus_id}: 内核 {bus['voltage_kv']} 相对参考 {reference} 误差 "
        f"{error_pct:.4f}% 超过 {TOLERANCE_PCT}%"
    )
    assert abs(bus["vm_pu"] - REFERENCE_VM_PU[bus_id]) <= 0.01


def test_buses_have_unique_ids_and_positive_voltage(result):
    ids = [bus["id"] for bus in result["buses"]]
    assert len(ids) == 9
    assert len(set(ids)) == 9
    assert set(ids) == set(range(1, 10))
    for bus in result["buses"]:
        assert math.isfinite(bus["voltage_kv"]) and bus["voltage_kv"] > 0
        assert math.isfinite(bus["vm_pu"]) and math.isfinite(bus["va_degree"])


def test_check_node_is_bus5_of_same_run(result):
    by_id = {bus["id"]: bus for bus in result["buses"]}
    check = result["check_node"]
    assert check["bus_id"] == 5
    assert check["unit"] == "kV"
    assert check["voltage_kv"] == by_id[5]["voltage_kv"]
    assert check["vm_pu"] == by_id[5]["vm_pu"]


def test_output_is_strict_json_without_nan_or_infinity(result):
    text = json.dumps(result, allow_nan=False)
    parsed = json.loads(text)
    assert len(parsed["buses"]) == 9
    for bus in parsed["buses"]:
        assert isinstance(bus["voltage_kv"], (int, float))
        assert math.isfinite(bus["voltage_kv"])


TOLERANCE_RATIO = Decimal("0.005")


def _within_tolerance(api_value, reference) -> bool:
    api = Decimal(str(api_value))
    ref = Decimal(str(reference))
    return abs(api - ref) / ref <= TOLERANCE_RATIO


def test_tolerance_boundary_rejects_just_over_half_percent():
    """SC27-01/02：0.5% 边界通过、0.5001% 失败，不使用浮点容差扩大业务阈值。"""
    ref = Decimal("340.5174")
    assert _within_tolerance(ref * Decimal("1.005"), ref)
    assert not _within_tolerance(ref * Decimal("1.005001"), ref)
    assert _within_tolerance(ref * Decimal("0.995"), ref)
    assert not _within_tolerance(ref * Decimal("0.994999"), ref)


def test_one_node_over_limit_cannot_be_averaged_away():
    """SC27-03：8 项通过、1 项超限，整次仍判失败。"""
    values = dict(REFERENCE_KV)
    values[9] = values[9] * (1 + 0.006)
    failed = [bus_id for bus_id in range(1, 10)
              if not _within_tolerance(values[bus_id], REFERENCE_KV[bus_id])]
    assert failed == [9]


def test_swapped_node_values_fail_by_id_not_by_position():
    """SC27-04：id=5 与 id=9 电压互换后按 id 比较必须失败。"""
    values = dict(REFERENCE_KV)
    values[5], values[9] = values[9], values[5]
    failed = [bus_id for bus_id in range(1, 10)
              if not _within_tolerance(values[bus_id], REFERENCE_KV[bus_id])]
    assert failed == [5, 9]
