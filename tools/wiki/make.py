#!/usr/bin/env python3
"""Makes the GitHub wiki out of the in-game guide.

    python3 tools/wiki/make.py <folder with dump.json and shots/> <clone of the wiki>

The guide is the one source: change a page there, and run this again. What only the wiki has
(front page, installing, questions) is in tools/wiki/pages. README.md beside this file says how
the pictures are taken.
"""
import json, os, re, shutil, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
GUIDE = REPO / 'mod/src/main/resources/assets/voltaic/guide/en_us'
LANG = json.loads((REPO / 'mod/src/main/resources/assets/voltaic/lang/en_us.json').read_text())
RAW = 'https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/'
shots, out = Path(sys.argv[1]), Path(sys.argv[2])
dump = json.loads((shots / 'dump.json').read_text())
ITEMS, FACTS = dump['items'], dump['pages']

# Sentences of the guide that only make sense on its own screen: (page, as it is there, as it is here).
REWORD = [tuple(r) for r in json.loads((HERE / 'reword.json').read_text())]
reworded = set()


class Page:
    def __init__(self, path):
        self.id = str(path.relative_to(GUIDE))[:-3]
        text = path.read_text()
        for page, old, new in REWORD:
            if page == self.id:
                if old not in text:
                    sys.exit(f'reword.json: {page} no longer says: {old}')
                text = text.replace(old, new)
                reworded.add((page, old))
        front, self.body = re.match(r'---\n(.*?)\n---\n?(.*)', text, re.S).groups()
        # a fence is known by its line in the file, as the guide itself knows it
        self.first = text[:text.index(self.body)].count('\n') + 1 if self.body else 0
        self.front, self.subs, key = {}, {}, None
        for line in front.split('\n'):
            line = re.sub(r'\s+#.*$', '', line) if line.startswith('#') else line
            if line.startswith('  ') and key:
                k, v = line.strip().split(': ', 1)
                self.subs.setdefault(key, {})[k] = v
            elif ':' in line:
                key, v = line.split(':', 1)
                self.front[key] = v.strip()
        self.section = self.id.split('/')[0] if '/' in self.id else ''
        self.index = self.id.endswith('/index')
        # a page with no pictures of its own may be newer than they are
        self.fact = FACTS.get(self.id) or {'title': self.front['title'], 'icon': self.front.get('icon', ''), 'picture': '', 'ends': [],
                                           'recipes': [], 'uses': [], 'widgets': {}}
        self.title = self.front.get('title') or self.fact['title']
        self.group = self.front.get('group', '')
        self.order = float(self.front.get('order', 0))
        self.summary = self.front.get('summary', '')


pages = {p.id: p for p in (Page(f) for f in sorted(GUIDE.rglob('*.md')))}
missed = [r[:2] for r in REWORD if (r[0], r[1]) not in reworded]
if missed:
    sys.exit(f'reword.json: no such page: {missed}')
del pages['index']
sections = sorted((p for p in pages.values() if p.index), key=lambda p: p.order)


def slug(title):
    s = re.sub('^[-−]', 'Minus ', title).replace('&', 'and').replace('×', 'x').replace('/', ' ')
    return re.sub(r'-+', '-', re.sub(r'[^A-Za-z0-9. ()-]', '', s).replace('(', '').replace(')', '').strip().replace(' ', '-'))


taken = {p.stem.lower() for p in (HERE / 'pages').glob('*.md')}
KIND = {'parts': 'board part', 'ready': 'machine', 'challenges': 'challenge', 'builds': 'project', 'principles': 'theory'}
for p in sorted(pages.values(), key=lambda p: (not p.index, p.section in KIND, p.id)):
    name = slug(p.title)
    if name.lower() in taken:
        name = slug(f'{p.title} {KIND.get(p.section, p.section)}')
    if name.lower() in taken:
        sys.exit(f'two pages would be called {name}')
    taken.add(name.lower())
    p.name = name

of_item = {}
for p in pages.values():
    for i in re.split(r',\s*', p.front.get('items', '')):
        if i:
            of_item.setdefault(i if ':' in i else 'voltaic:' + i, p)
for p in pages.values():
    i = p.front.get('item')
    if i:
        of_item[i if ':' in i else 'voltaic:' + i] = p


def anchor(text):
    """What GitHub calls a heading."""
    t = re.sub(r'\[([^]]*)\]\([^)]*\)', r'\1', text).replace('*', '').replace('`', '').lower()
    return re.sub(r'[^\w\- ]', '', t).strip().replace(' ', '-')


def heads(p):
    return [re.sub(r'^\?\s*', '', h) for h in re.findall(r'^##+ (.*)$', p.body, re.M)]


def simple(s):
    return re.sub(r'[^a-z0-9]+', '', s.lower())


def link(m, here):
    text, to = m.group(1), m.group(2)
    kind, _, rest = to.partition(':')
    if kind == 'key':
        return '<kbd>H</kbd>'
    if kind == 'https':
        return m.group(0)
    if kind == 'term':
        text = text or rest
        want = [h for h in heads(pages['glossary/index']) if simple(h) == simple(rest)]
        if not want:
            sys.exit(f'{here.id}: no term {rest}')
        return f'[{text}](Glossary#{anchor(want[0])})'
    if kind == 'item':
        text = text or ITEMS[rest]
        p = of_item.get(rest)
        return f'[{text}]({p.name})' if p and p is not here else text
    if kind == 'guide':
        page, _, at = rest.partition('#')
        if page == 'index':
            return f'[{text}](Home)'
        p = here if not page else pages.get(page) or pages.get(page + '/index')
        if not p:
            sys.exit(f'{here.id}: no page {page}')
        text = text or p.title
        if at:
            want = [h for h in heads(p) if simple(h) == simple(at)]
            if not want:
                sys.exit(f'{here.id}: {p.id} has no heading {at}')
            return f'[{text}]({"" if p is here else p.name}#{anchor(want[0])})'
        return f'[{text}]({p.name})' if p is not here else text
    sys.exit(f'{here.id}: what is {to}?')


def words(text, here):
    return re.sub(r'\[([^]]*)\]\(((?:guide|item|term|key|https):[^)]*)\)', lambda m: link(m, here), text)


used, photos = set(), set()


def picture(name, alt, width=None, right=False):
    f = shots / 'shots' / (name + '.png')
    if not f.exists() and not os.environ.get('DRAFT'):
        sys.exit(f'no picture {f}')
    used.add(name)
    alt = re.sub(r'\[([^]]*)\]\([^)]*\)', r'\1', alt).replace('"', "'").replace('*', '').replace('`', '').replace('\n', ' ')
    size = f' width="{width}"' if width else ''
    return f'<img src="{RAW}{name}.png" alt="{alt}"{size}{" align=" + chr(34) + "right" + chr(34) if right else ""}>'


def have(name):
    return (shots / 'shots' / (name + '.png')).exists()


def stuff(slot, here):
    """One slot of a recipe in words."""
    if not slot['any'] and not slot['notes']:
        return None
    # a slot that takes a tag names the first that fits
    i = slot['any'][0] if slot['any'] else ''
    text = slot['name']
    p = of_item.get(i)
    text = f'[{text}]({p.name})' if p and p is not here else text
    if slot['notes'] and not slot['notes'][0].endswith('%') and slot['amount']:
        text = slot['notes'][0]
        text = f'[{text}]({p.name})' if p and p is not here else text
    elif slot['amount'].endswith('%'):
        text += f' ({slot["amount"]})'
    return text, slot['count']


def recipe(rs, here):
    rows = ['| How | Takes | Makes |', '|---|---|---|']
    for r in rs:
        sides = []
        for side in (r['in'], r['out']):
            n = {}
            for s in side:
                got = stuff(s, here)
                if got:
                    n[got[0]] = n.get(got[0], 0) + got[1]
            sides.append(', '.join(f'{c} × {t}' if c > 1 else t for t, c in n.items()))
        how = r['how'] + ''.join(f', {x.lower()}' for x in r['needs'])
        rows.append(f'| {how} | {sides[0]} | {sides[1]} |')
    return '\n'.join(rows)


def fields(lines):
    out = []
    for l in lines:
        if ':' in l:
            k, v = l.split(':', 1)
            out.append((k.strip(), v.strip()))
    return out


def cards(ids, here):
    rows = ['| | |', '|---|---|']
    for i in ids:
        p = pages.get(i) or pages[i + '/index']
        rows.append(f'| **[{p.title}]({p.name})** | {words(p.summary, here)} |')
    return '\n'.join(rows)


STAGES = [dict(fields(m.split('\n'))) for m in re.findall(r'^```stage\n(.*?)\n```$', pages['start/index'].body, re.M | re.S)]


def stage_name(s):
    way = [x['id'] for x in STAGES if 'after' not in x]
    return (f'{way.index(s["id"]) + 1}. ' if s['id'] in way else '') + s['name']


def widget(kind, lines, no, here, state):
    f = fields(lines)
    get = lambda k: [v for a, v in f if a == k]
    name = here.id.replace('/', '-') + f'-{no}'
    cap = ' '.join(get('caption'))
    said = words(cap, here)
    if kind in ('demo', 'rig'):
        got = [picture(name, cap or here.title)]
        note = f'*{said}*' if said else ''
        if not state['told']:
            state['told'] = True
            note += ('<br>' if note else '') + '<sub>In the game\'s guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>'
        got.append(note)
        goals = [g.rsplit('|', 1)[0].strip() for g in get('goal')]
        if goals:
            got.append('\n'.join(f'- [ ] **Try:** {words(g, here)}' for g in goals))
            if have(name + '-b'):
                got.append(f'<details><summary>Show the answer</summary>\n\n{picture(name + "-b", "The same circuit, solved")}\n\n</details>')
        return '\n\n'.join(g for g in got if g)
    if kind == 'curve':
        return picture(name, cap or 'Chart') + (f'\n\n*{said}*' if said else '')
    if kind == 'view':
        return picture(name, ', '.join(re.sub(r'\[.*?\]', '', b) for b in get('block')))
    if kind == 'machine':
        return picture(name, here.title + ', from outside') + '\n\n<details><summary>Look inside</summary>\n\n' \
            + picture(name + '-b', here.title + ', opened') + '\n\n</details>'
    if kind == 'recipe':
        return picture(name, 'Recipes', ) + '\n\n' + recipe(here.fact['widgets'][str(no)], here)
    if kind == 'cards':
        return cards([x for v in get('pages') for x in re.split(r',\s*', v)], here)
    if kind == 'challenge':
        key = 'challenge.voltaic.' + get('id')[0]
        steps = [v for k, v in LANG.items() if k.startswith(key + '.step.')]
        return f'**{LANG[key + ".goal"]}**\n\n' + '\n'.join(f'- [ ] {s}' for s in steps) + '\n\n<!-- or the next list runs into this one -->'
    if kind == 'path':
        way, more = [s for s in STAGES if 'after' not in s], [s for s in STAGES if 'after' in s]
        row = lambda some, by: by.join(f'[{s["name"]}](#{anchor(stage_name(s))})' for s in some)
        return f'{row(way, " → ")}\n\nThen go where you like: {row(more, " · ")}'
    if kind == 'stage':
        s = next(s for s in STAGES if s['id'] == get('id')[0])
        after = [a for a in STAGES if a['id'] == s.get('after')]
        got = [f'### {stage_name(s)}', f'**{words(s["gives"], here)}**' + (f' After *{after[0]["name"]}*.' if after else ''),
               f'You need: {words(s["needs"], here)}.']
        read = [x for v in get('read') for x in re.split(r',\s*', v)]
        if read:
            got.append('Read: ' + ', '.join(words(f'[](guide:{x})', here) for x in read) + '.')
        steps = []
        for k, v in f:
            what, _, text = (x.strip() for x in v.partition('|'))
            if k == 'make':
                steps.append(f'- [ ] Make {words(f"[](item:{what if ":" in what else "voltaic:" + what})", here)}. {words(text, here)}')
            elif k == 'do':
                steps.append(f'- [ ] Get working: {words(f"[](guide:challenges/{what})", here)}. {words(text, here) or pages["challenges/" + what].summary}')
        return '\n\n'.join(got + ['\n'.join(steps)])
    sys.exit(f'{here.id}:{no}: a {kind}?')


CALL = {'NOTE': 'Note', 'TIP': 'Tip', 'IMPORTANT': 'Important', 'WARNING': 'Warning', 'DANGER': 'Danger'}


def body(p):
    lines, res, i, folded, state = p.body.split('\n'), [], 0, False, {'told': False}
    while i < len(lines):
        l = lines[i]
        fence = re.match(r'^```(\w*)$', l)
        if fence:
            j = i + 1
            while lines[j] != '```':
                j += 1
            kind, inside = fence.group(1), lines[i + 1:j]
            # an author's own block of code has no name the guide knows
            if kind in ('demo', 'rig', 'curve', 'view', 'machine', 'recipe', 'cards', 'challenge', 'path', 'stage'):
                res.append(widget(kind, inside, p.first + i, p, state))
            else:
                res += ['```'] + inside + ['```']
            i = j + 1
            continue
        head = re.match(r'^(#+) (\? )?(.*)$', l)
        if head:
            if folded and len(head.group(1)) <= 2:
                res += ['', '</details>', '']
                folded = False
            if head.group(2):
                res += [f'<details><summary><b>{head.group(3)}</b></summary>', '']
                folded = True
            else:
                res.append(f'{head.group(1)} {words(head.group(3), p)}')
            i += 1
            continue
        call = re.match(r'^> \[!(\w+)\]$', l)
        if call:
            i += 1
            first = True
            while i < len(lines) and lines[i].startswith('>'):
                t = words(lines[i][1:].strip(), p)
                res.append(f'> **{CALL[call.group(1)]}:** {t}' if first else f'> {t}')
                first = False
                i += 1
            continue
        res.append(words(l, p))
        i += 1
    if folded:
        res += ['', '</details>']
    return '\n'.join(res).strip()


def chapter(s):
    return [p for p in pages.values() if p.section == s.section and not p.index]


def grouped(s):
    """A chapter's groups in order, each with its pages in order."""
    got = []
    for g, name in s.subs.get('groups', {}).items():
        ps = sorted((p for p in chapter(s) if p.group == g), key=lambda p: (p.order, p.title))
        if ps:
            got.append((name, ps))
    rest = [p for p in chapter(s) if p.group not in s.subs.get('groups', {})]
    if rest:
        got.append(('More', sorted(rest, key=lambda p: (p.order, p.title))))
    return got


def icon(p, size=32):
    i = p.fact['icon']
    return picture('icon-' + i.split(':')[1], '', size) if i and have('icon-' + i.split(':')[1]) else ''


def write(p):
    o = []
    base = p.id.replace('/', '-')
    if not p.index:
        s = pages[p.section + '/index']
        o.append(f'[{s.title}]({s.name})' + (f' › {s.subs["groups"][p.group]}' if p.group in s.subs.get('groups', {}) else ''))
        if p.fact['picture'] and have(base):
            o.append(picture(base, p.title, 320, True))
    if p.summary:
        o.append(f'**{words(p.summary, p)}**')
    if p.index:
        o.append(body(p))
        for name, ps in grouped(p):
            o.append(f'## {name}')
            o.append('\n'.join(['| | | |', '|---|---|---|'] + [f'| {icon(q)} | **[{q.title}]({q.name})** | {words(q.summary, p)} |' for q in ps]))
        return '\n\n'.join(x for x in o if x) + '\n'
    o.append(body(p))
    ends = [e for e in p.fact['ends'] if e[2]]
    if ends:
        part = p.fact['picture'] == 'part'
        o.append(f'## {"Leads" if part else "Terminals"}')
        o.append('\n'.join([f'| {"Lead" if part else "Terminal"} | What it is for |', '|---|---|']
                           + [f'| **{e[1]}** | {words(e[2], p)} |' for e in ends]))
    if p.fact['recipes'] and have(base + '-recipe'):
        o += ['## Making it', picture(base + '-recipe', 'Recipe'), recipe(p.fact['recipes'], p)]
    uses = []
    for i in p.fact['uses']:
        q = of_item.get(i)
        uses.append(f'[{ITEMS[i]}]({q.name})' if q and q is not p else ITEMS[i])
    if uses:
        o += ['## Used to make', ', '.join(dict.fromkeys(uses))]
    see = [x for x in re.split(r',\s*', p.front.get('see', '')) if x]
    if see:
        o += ['## See also', cards(see, p)]
    return '\n\n'.join(x for x in o if x) + '\n'


def photo(path, alt, width):
    photos.add(path)
    return f'<img src="{RAW}{Path(path).name}" alt="{alt}"' + (f' width="{width}"' if width else '') + '>'


def own(text):
    """The wiki's own pages may use the guide's links, and {picture:name:alt:width}."""
    here = type('Own', (), {'id': 'wiki', 'name': ''})()
    text = re.sub(r'\{picture:([^:}]+):([^:}]*):?(\d*)\}', lambda m: picture(m.group(1), m.group(2), m.group(3) or None), text)
    text = re.sub(r'\{photo:([^:}]+):([^:}]*):?(\d*)\}', lambda m: photo(m.group(1), m.group(2), m.group(3)), text)
    text = re.sub(r'\{chapters\}', lambda m: '\n'.join(['| | | |', '|---|---|---|'] + [
        f'| {icon(s)} | **[{s.title}]({s.name})** | {words(s.summary, s)} |' for s in sections]), text)
    return words(text, here)


def sidebar():
    o = ['**[Home](Home)**', '', '[Install](Install) · [Questions](Questions-and-answers)', '',
         f'[Your first lamp]({pages["learn/first_lamp"].name})', '']
    for s in sections:
        ps = [p for _, g in grouped(s) for p in g]
        if s.section in ('glossary', 'parts') or not ps:
            o += [f'**[{s.title}]({s.name})**', '']
            continue
        o += [f'<details><summary><b>{s.title}</b></summary>', '', f'- [All of it]({s.name})']
        o += [f'- [{p.title}]({p.name})' for p in ps] + ['', '</details>', '']
    o += ['', '[Servers and settings](Servers-and-settings) · [About the mod](About-the-mod)']
    return '\n'.join(o) + '\n'


for f in out.glob('*.md'):
    f.unlink()
for p in pages.values():
    (out / (p.name + '.md')).write_text(write(p))
for f in (HERE / 'pages').glob('*.md'):
    (out / f.name).write_text(own(f.read_text()))
(out / '_Sidebar.md').write_text(sidebar())
(out / '_Footer.md').write_text('Press <kbd>H</kbd> in the game for the same pages, with circuits that run. '
                                '· [Report a bug](https://github.com/BernasDzn/create-voltaic/issues)\n')
pics = out / 'images'
shutil.rmtree(pics, ignore_errors=True)
pics.mkdir(parents=True)
for n in used:
    if have(n):
        shutil.copy(shots / 'shots' / (n + '.png'), pics)
for f in photos:
    shutil.copy(REPO / f, pics)
print(len(pages), 'pages of the guide,', len(list((HERE / 'pages').glob('*.md'))), 'of its own,', len(used), 'pictures')
