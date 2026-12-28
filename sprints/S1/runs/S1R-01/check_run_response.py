import json, re, sys

path = sys.argv[1]
d = json.load(open(path, encoding='utf-8'))
run_id = d.get('run_id')
uuid4 = bool(run_id) and bool(re.fullmatch(
    r'[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}', str(run_id)))
checks = {
    'converged==true': d.get('converged') is True,
    'run_id present': bool(run_id),
    'run_id is UUIDv4': uuid4,
    'buses count == 9': len(d.get('buses') or []) == 9,
    'check_node bus 5': (d.get('check_node') or {}).get('bus_id') == 5,
}
print('RESPONSE: converged=%s run_id=%s buses=%d check_bus=%s' % (
    d.get('converged'), run_id, len(d.get('buses') or []), (d.get('check_node') or {}).get('bus_id')))
ok = True
for k, v in checks.items():
    print(('PASS' if v else 'FAIL'), k)
    ok = ok and v
sys.exit(0 if ok else 1)
