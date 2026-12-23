#!/usr/bin/env python3
"""Writes the Ponder scene text into the lang file.

Ponder reads scene text from lang keys voltaic.ponder.<scene>.header / .text_N, numbered in
the order the scene code calls .text(...), and formats them: a % has to be written %%, or the
callout reads "Format error". This reads VoltaicPonderScenes.java and rewrites
every voltaic.ponder.* key in en_us.json. Run after changing any scene text.
"""
import json, os, re

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'mod', 'src', 'main')
SRC = os.path.join(ROOT, 'java', 'io', 'github', 'bernasdzn', 'voltaic', 'client', 'ponder', 'VoltaicPonderScenes.java')
LANG = os.path.join(ROOT, 'resources', 'assets', 'voltaic', 'lang', 'en_us.json')

STR = r'"((?:[^"\\]|\\.)*)"'
CONCAT = STR + r'(?:\s*\+\s*' + STR + r')*'

def literal(expr):
    return ''.join(json.loads('"' + m + '"') for m in re.findall(STR, expr))

src = open(SRC, encoding='utf-8').read()
keys = {}
scene = None
n = 0
for m in re.finditer(r'scene\.title\(\s*' + STR + r'\s*,\s*(' + CONCAT + r')\s*\)|\.text\(\s*(' + CONCAT + r')\s*\)', src):
    if m.group(1) is not None:
        scene, n = m.group(1), 0
        keys[f'voltaic.ponder.{scene}.header'] = literal(m.group(2)).replace('%', '%%')
    elif scene is not None:
        n += 1
        keys[f'voltaic.ponder.{scene}.text_{n}'] = literal(m.group(5)).replace('%', '%%')

lang = json.load(open(LANG, encoding='utf-8'))
lang = {k: v for k, v in lang.items() if not k.startswith('voltaic.ponder.')}
lang.update(keys)
with open(LANG, 'w', encoding='utf-8') as f:
    json.dump(lang, f, indent=2, ensure_ascii=False)
    f.write('\n')
print(len(keys), 'ponder keys')
