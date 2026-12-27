#!/usr/bin/env python3
"""Cross-check the HTTP-run result against the independent PYPOWER reference table."""
import json

run = json.load(open('sprints/S1/runs/S1-004/dev_run_ieee9_wscc.json', encoding='utf-8'))
ref = json.load(open(r'C:/Users/lch/AppData/Local/hermes/kanban/attachments/t_2784fb79/reference_pypower.json', encoding='utf-8'))


def nodes(d):
    out = {}
    for b in d.get('nodes', d.get('buses', [])):
        bid = b.get('bus_id', b.get('id'))
        out[bid] = (round(b['vm_pu'], 6), round(b['voltage_kv'], 4))
    return out


rn, rf = nodes(run), nodes(ref)
ok = True
for bid in sorted(rf):
    r = rf[bid]
    g = rn.get(bid)
    match = g == r
    ok = ok and match
    print(f"bus {bid}: run={g} ref={r} {'OK' if match else 'MISMATCH'}")
cn = run.get('check_node', {})
print('check_node:', cn)
verdict = ok and len(rn) == len(rf) == 9 and run.get('converged') is True and cn.get('bus_id') == 5 \
    and abs(cn.get('voltage_kv', 0) - 336.5379) < 1e-9
print('converged:', run.get('converged'), '| bus count:', len(rn), '| VERDICT:', 'ALL MATCH' if verdict else 'DIFF')
