# yosys JSON -> one gate a line: CELL out in...; first lines: ports
import json, sys
j = json.load(open(sys.argv[1])); top = sys.argv[2]
m = j['modules'][top]
def b(x): return {'0': 'gnd', '1': 'vcc', 'x': 'gnd'}.get(x, f'n{x}') if isinstance(x, str) else f'n{x}'
out = []
for n, p in m['ports'].items():
    out.append(f"{'IN' if p['direction'] == 'input' else 'OUT'} {n} " + ' '.join(b(x) for x in p['bits']))
order = {'INV': 'A', 'BUF': 'A', 'DFF': 'CD', 'CG': None}
for n, c in m['cells'].items():
    t = c['type'].lstrip('\\'); k = {a: b(v[0]) for a, v in c['connections'].items() if v}
    if t == 'DFF': out.append(f"DFF {k.get('Q','-')} {k.get('QN','-')} {k['D']} {k['C']}")
    elif t == 'CG': out.append(f"CG {k['GCLK']} {k['CLK']} {k['EN']}")
    elif t in ('ZERO', 'ONE'): out.append(f"{t} {k['Y']}")
    else: out.append(f"{t} {k['Y']} " + ' '.join(k[a] for a in 'ABCD' if a in k))
open(sys.argv[3], 'w').write('\n'.join(out) + '\n')
from collections import Counter
print(Counter(l.split()[0] for l in out))
