# -*- coding: utf-8 -*-
# SPDX-FileCopyrightText: Copyright SConnect, Inc.
# SPDX-License-Identifier: BUSL-1.1
"""仿真内核的回归测试。

跑法（在仓库根目录）：
    <venv>/Scripts/python.exe -m pytest script/simulation -q

断言守的是四件事：
  1. 数值本身没跑偏（Bus 5 必须是 336.5379 kV）；
  2. 频率真的从契约来（50 Hz 必须算出 333.86，不是默认值）；
  3. 契约写错时要失败，而不是算出一个看起来正常的结果；
  4. 节点编号按 IEEE 1-9，不是数组下标 0-8。
"""
from __future__ import annotations

import copy
import json
from pathlib import Path

import pytest

from simulate import run

CASE_PATH = (
    Path(__file__).resolve().parent.parent.parent
    / "deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json"
)

EXPECTED_BUS5_KV = 336.5379
EXPECTED_BUS5_KV_50HZ = 333.8632


@pytest.fixture(scope="module")
def case() -> dict:
    return json.loads(CASE_PATH.read_text(encoding="utf-8"))


def test_case_file_exists():
    assert CASE_PATH.exists(), f"算例契约不在预期位置: {CASE_PATH}"


def test_bus5_voltage_60hz(case):
    result = run(case)
    assert result["converged"] is True
    assert result["f_hz"] == 60.0
    assert result["check_node"]["bus_id"] == 5
    assert result["check_node"]["unit"] == "kV"
    assert result["check_node"]["voltage_kv"] == pytest.approx(EXPECTED_BUS5_KV, abs=1e-4)


def test_frequency_comes_from_contract(case):
    """把 f_hz 改成 50，结果必须跟着变。

    这条防的是"悄悄用了默认值"：pandapower 的 create_empty_network 默认 50 Hz，
    如果代码不显式传 f_hz，60 Hz 的算例会算出 333.86，不抛任何错。
    """
    spec = copy.deepcopy(case)
    spec["f_hz"] = 50.0
    result = run(spec)
    assert result["converged"] is True
    assert result["f_hz"] == 50.0
    assert result["check_node"]["voltage_kv"] == pytest.approx(EXPECTED_BUS5_KV_50HZ, abs=1e-3)


def test_bus_type_mismatch_reported_as_failure(case):
    """契约里的 bus_type 与实际推断不一致时，返回失败而不是抛异常。

    为什么是返回值而不是异常：这是"调用方给的算例数据有问题"，属于业务失败，
    和"潮流不收敛"走同一条返回路径，页面按同一个逻辑展示。
    异常留给"服务本身坏了"。
    """
    spec = copy.deepcopy(case)
    spec["bus_type"]["5"] = "slack"  # 实际按元件推断是 pq
    result = run(spec)
    assert result["converged"] is False
    assert "error" in result
    assert "5" in result["error"]


def test_missing_bus_type_is_tolerated(case):
    """老契约没有 bus_type 字段时不能报错，否则破坏向后兼容。"""
    legacy = copy.deepcopy(case)
    legacy.pop("bus_type", None)
    result = run(legacy)
    assert result["converged"] is True
    assert result["check_node"]["voltage_kv"] == pytest.approx(EXPECTED_BUS5_KV, abs=1e-4)


def test_repeated_runs_agree(case):
    """同一份契约跑两次，结果必须逐位相同。

    这条守的是"可复现"——组员 5 要连续跑五次证明结果稳定，
    如果内核本身带随机性（浮点累加顺序、字典遍历），五次数据就没意义。
    """
    first = run(copy.deepcopy(case))
    second = run(copy.deepcopy(case))
    assert first["check_node"]["voltage_kv"] == second["check_node"]["voltage_kv"]


@pytest.mark.parametrize("field", ["loads", "lines", "slack", "generators"])
def test_missing_structural_field_is_reported(case, field):
    """缺少结构性字段时必须失败。

    这些字段缺失时 pandapower 不会报错：没有 loads 就是一个"零负荷电网"，
    没有 lines 就是"九个孤立的节点"。两种都能算完，返回一个看起来正常的
    电压值——错得最隐蔽的那一类。
    """
    spec = copy.deepcopy(case)
    spec.pop(field, None)
    result = run(spec)
    assert result["converged"] is False
    assert field in result["error"]


@pytest.mark.parametrize("field", ["loads", "lines"])
def test_null_structural_field_is_reported(case, field):
    """键在、值为 null 也要拒——否则会被当成空数组，又变回静默算错。"""
    spec = copy.deepcopy(case)
    spec[field] = None
    result = run(spec)
    assert result["converged"] is False
    assert field in result["error"]


def test_missing_check_bus_id_is_reported(case):
    """契约必须指明核对哪个节点；缺失时失败，而不是回落到某个默认值。"""
    spec = copy.deepcopy(case)
    spec.pop("check_bus_id", None)
    result = run(spec)
    assert result["converged"] is False
    assert "check_bus_id" in result["error"]


def test_empty_bus_type_value_is_skipped(case):
    """单个节点的值留空，等同没有声明，不能因此报错。"""
    spec = copy.deepcopy(case)
    spec["bus_type"]["5"] = ""
    result = run(spec)
    assert result["converged"] is True
    assert result["check_node"]["voltage_kv"] == pytest.approx(EXPECTED_BUS5_KV, abs=1e-4)


def test_all_buses_reported(case):
    result = run(case)
    ids = [b["id"] for b in result["buses"]]
    assert ids == list(range(1, 10)), "节点号必须是 IEEE 1-9，不是数组下标 0-8"
