"""An assembler for the 65C02, for the programs of the Voltaic-65.

    python3 tools/computer/asm.py basic.s basic.rom [listing]     32 KB image, $8000 to $FFFF

A line is `label: op operand ; comment`. Labels that start with @ belong to the last one that doesn't. `name = value` names a
number. Directives: .org, .byte (numbers and "text"), .word, .res n, .align n, .include "file", .squares 0 or 1, .macro name a b ... / .endm (\\a in the body),
.if name / .endif (what is between counts unless the name stands for 0).
Numbers: 12, $0C, %1100, 'c'. Operators: + - * / & | ^ << >> ( ), < and > for the low and high byte, * for here. A branch to somewhere too
far becomes one over a jump; $00FF, with all four digits, isn't taken for the zero page.
"""
import os
import re
import sys

MODES = {  # by the operand's form: name, bytes after the opcode
    'imp': 0, 'acc': 0, 'imm': 1, 'zp': 1, 'zpx': 1, 'zpy': 1, 'abs': 2, 'absx': 2, 'absy': 2, 'ind': 2, 'indx': 1, 'indy': 1, 'izp': 1,
    'iax': 2, 'rel': 1}
OPS = {}


def op(name, **modes):
    OPS[name] = {m.strip('_'): c for m, c in modes.items()}


for name, base in (('ora', 0x00), ('and', 0x20), ('eor', 0x40), ('adc', 0x60), ('sta', 0x80), ('lda', 0xA0), ('cmp', 0xC0), ('sbc', 0xE0)):
    op(name, imm=base + 9, zp=base + 5, zpx=base + 0x15, abs=base + 0xD, absx=base + 0x1D, absy=base + 0x19, indx=base + 1,
       indy=base + 0x11, izp=base + 0x12)
del OPS['sta']['imm']
for name, base in (('asl', 0x00), ('rol', 0x20), ('lsr', 0x40), ('ror', 0x60)):
    op(name, acc=base + 0xA, zp=base + 6, zpx=base + 0x16, abs=base + 0xE, absx=base + 0x1E)
op('inc', acc=0x1A, zp=0xE6, zpx=0xF6, abs=0xEE, absx=0xFE)
op('dec', acc=0x3A, zp=0xC6, zpx=0xD6, abs=0xCE, absx=0xDE)
op('bit', imm=0x89, zp=0x24, zpx=0x34, abs=0x2C, absx=0x3C)
op('ldx', imm=0xA2, zp=0xA6, zpy=0xB6, abs=0xAE, absy=0xBE)
op('ldy', imm=0xA0, zp=0xA4, zpx=0xB4, abs=0xAC, absx=0xBC)
op('stx', zp=0x86, zpy=0x96, abs=0x8E)
op('sty', zp=0x84, zpx=0x94, abs=0x8C)
op('stz', zp=0x64, zpx=0x74, abs=0x9C, absx=0x9E)
op('cpx', imm=0xE0, zp=0xE4, abs=0xEC)
op('cpy', imm=0xC0, zp=0xC4, abs=0xCC)
op('trb', zp=0x14, abs=0x1C)
op('tsb', zp=0x04, abs=0x0C)
op('jmp', abs=0x4C, ind=0x6C, iax=0x7C)
op('jsr', abs=0x20)
for name, c in dict(bpl=0x10, bmi=0x30, bvc=0x50, bvs=0x70, bra=0x80, bcc=0x90, bcs=0xB0, bne=0xD0, beq=0xF0).items():
    op(name, rel=c)
for name, c in dict(brk=0, php=8, clc=0x18, plp=0x28, sec=0x38, rti=0x40, pha=0x48, cli=0x58, phy=0x5A, rts=0x60, pla=0x68, sei=0x78,
                    ply=0x7A, dey=0x88, txa=0x8A, tya=0x98, txs=0x9A, tay=0xA8, tax=0xAA, clv=0xB8, tsx=0xBA, iny=0xC8, wai=0xCB,
                    dex=0xCA, cld=0xD8, phx=0xDA, stp=0xDB, inx=0xE8, nop=0xEA, sed=0xF8, plx=0xFA).items():
    op(name, imp=c)


class Unknown(Exception):
    pass


class Assembler:
    def __init__(self):
        self.names, self.listing = {}, []
        self.pass_ = 0
        self.far = set()

    def value(self, text, here, scope):
        """What an expression comes to."""
        toks = re.findall(r"'(?:\\.|.)'|\$[0-9A-Fa-f]+|%[01]+|\d+|[A-Za-z_@.][\w@.]*|<<|>>|[-+*/&|^()<>~]", text)
        if ''.join(toks) != re.sub(r"\s+(?=(?:[^']*'[^']*')*[^']*$)", '', text) and ''.join(toks) != text.replace(' ', ''):
            raise SyntaxError(f'cannot read {text!r}')
        at = 0

        def peek():
            return toks[at] if at < len(toks) else None

        def take():
            nonlocal at
            at += 1
            return toks[at - 1]

        def atom():
            t = take()
            if t == '(':
                v = level(0)
                assert take() == ')'
                return v
            if t == '-':
                return -atom()
            if t == '~':
                return ~atom()
            if t == '*':
                return here
            if t[0] == "'":
                return {'n': 10, 'r': 13, '0': 0}.get(t[2], ord(t[2])) if t[1] == '\\' else ord(t[1])
            if t[0] == '$':
                return int(t[1:], 16)
            if t[0] == '%':
                return int(t[1:], 2)
            if t[0].isdigit():
                return int(t)
            n = scope + t if t[0] == '@' else t
            if n not in self.names:
                raise Unknown(n)
            return self.names[n]
        ranks = [('|',), ('^',), ('&',), ('<<', '>>'), ('+', '-'), ('*', '/')]

        def level(r):
            if r == 0 and peek() in ('<', '>'):
                low = take() == '<'
                v = level(0)
                return v & 255 if low else v >> 8 & 255
            if r == len(ranks):
                return atom()
            v = level(r + 1)
            while peek() in ranks[r]:
                o, w = take(), None
                w = level(r + 1)
                v = {'|': v | w, '^': v ^ w, '&': v & w, '+': v + w, '-': v - w, '*': v * w}.get(o) if o in '|^&+-*' else \
                    v << w if o == '<<' else v >> w if o == '>>' else v // w
            return v
        v = level(0)
        if at != len(toks):
            raise SyntaxError(f'cannot read {text!r}')
        return v

    def lines(self, text):
        """The source without comments, macros spelt out: (number, line)."""
        macros, body, name, count = {}, None, None, [0]

        def bare(l):
            out, q = '', None
            for i, c in enumerate(l):
                if q:
                    q = None if c == q and not (l[i - 1] == '\\' and l[i - 2] != '\\') else q
                elif c == '"' or c == "'" and i + 2 < len(l) and (l[i + 2] == "'" or l[i + 1] == '\\'):
                    q = c
                elif c == ';':
                    break
                out += c
            return out.rstrip()

        def spell(n, l):
            m = re.match(r'\s*(?:([A-Za-z_@]\w*):)?\s*(\w+)(?:\s+(.*))?$', l)
            if m and m[2] in macros:
                if m[1]:
                    yield n, m[1] + ':'
                args, lines = macros[m[2]]
                given = [a.strip() for a in m[3].split(',')] if m[3] else []
                if len(given) != len(args):
                    raise SyntaxError(f'line {n}: {m[2]} takes {len(args)}')
                count[0] += 1
                for b in lines:
                    for a, v in zip(args, given):
                        b = b.replace('\\' + a, v)
                    yield from spell(n, b.replace('\\@', f'_{count[0]}'))
            else:
                yield n, l
        for n, l in enumerate(text.split('\n'), 1):
            l = bare(l)
            if l.strip().startswith('.macro'):
                name, *args = l.split()[1:]
                body = []
                macros[name] = (args, body)
            elif l.strip() == '.endm':
                body = None
            elif body is not None:
                body.append(l)
            elif l.strip():
                yield from spell(n, l)

    def run(self, text):
        source = list(self.lines(text))
        before = None
        for self.pass_ in range(40):
            self.unknown = set()
            out = self.once(source)
            if before == self.names and not self.unknown:
                return out
            before = dict(self.names)
        raise SyntaxError('unknown: ' + ', '.join(sorted(self.unknown)))

    def once(self, source):
        pc, scope, out = 0x8000, '', {}
        self.listing = []
        self.sizes = getattr(self, 'sizes', {})
        here = set()
        skips = []

        def val(t, or_else=0x1234):
            try:
                return self.value(t, pc, scope)
            except Unknown as e:
                self.unknown.add(f'{e} (line {n})')
                return or_else
        for index, (n, line) in enumerate(source):
            try:
                l = line.strip()
                if l.startswith('.if ') or l == '.endif':
                    if l == '.endif':
                        skips.pop()
                    else:
                        skips.append(any(skips) or not val(l[4:]))
                    continue
                if any(skips):
                    continue
                m = re.match(r'([A-Za-z_]\w*)\s*=\s*(.+)$', l)
                if m:
                    self.names[m[1]] = val(m[2])
                    continue
                m = re.match(r'([A-Za-z_@]\w*):\s*(.*)$', l)
                if m:
                    if m[1][0] != '@':
                        scope = m[1]
                    key = scope + m[1] if m[1][0] == '@' else m[1]
                    if key in here:
                        raise SyntaxError(f'{key} is here twice')
                    here.add(key)
                    self.names[key] = pc
                    l = m[2]
                    if not l:
                        continue
                word, _, rest = l.partition(' ')
                word, rest = word.lower(), rest.strip()
                data = []
                if word == '.org':
                    pc = val(rest)
                    continue
                if word == '.res':
                    pc += val(rest)
                    continue
                if word == '.align':
                    pc = -(-pc // val(rest)) * val(rest)
                    continue
                if word == '.squares':          # a quarter of the squares of 0 to 510, the low bytes or the high
                    data = [i * i // 4 >> 8 * val(rest) & 255 for i in range(511)]
                elif word in ('.byte', '.word'):
                    for p in re.findall(r'"(?:\\.|[^"])*"|(?:\'(?:\\.|.)\'|[^,"])+', rest):
                        p = p.strip()
                        if not p:
                            continue
                        if p[0] == '"':
                            data += [ord(c) for c in p[1:-1].encode().decode('unicode_escape')]
                        elif word == '.byte':
                            data.append(val(p) & 255)
                        else:
                            v = val(p)
                            data += [v & 255, v >> 8 & 255]
                else:
                    data = self.instruction(word, rest, val, pc, index)
                self.listing.append((pc, data, line, n))
                for b in data:
                    if pc in out:
                        raise SyntaxError(f'${pc:04X} is taken')
                    out[pc] = b
                    pc += 1
            except (SyntaxError, AssertionError, KeyError, IndexError) as e:
                raise SyntaxError(f'line {n}: {line.strip()}: {e!r}') from None
        return out

    def instruction(self, word, rest, val, pc, index):
        modes = OPS[word]
        r = rest.replace(' ', '') if "'" not in rest else rest
        low = r.lower()
        if 'rel' in modes:
            v = val(r, pc + 2)
            d = v - pc - 2
            # what is too far takes a jump, and keeps it, so that the passes come to an end
            if self.pass_ > 0 and not -128 <= d <= 127:
                self.far.add(index)
            if index in self.far:
                jump = [0x4C, v & 255, v >> 8 & 255]
                return jump if word == 'bra' else [modes['rel'] ^ 0x20, 3] + jump
            return [modes['rel'], d & 255]
        if not r:
            return [modes['imp'] if 'imp' in modes else modes['acc']]
        if low == 'a':
            return [modes['acc']]
        if r[0] == '#':
            return [modes['imm'], val(r[1:]) & 255]

        def sized(short, long_, text):
            v = val(text)
            key = (index, word)
            if short in modes and long_ not in modes:
                return [modes[short], v & 255]
            # (what was long once stays long, so that the passes come to an end)
            if short in modes and 0 <= v < 256 and not self.sizes.get(key) and not re.fullmatch(r'\$[0-9A-Fa-f]{4}', text):
                return [modes[short], v]
            self.sizes[key] = self.pass_ > 0 and v > 255
            return [modes[long_], v & 255, v >> 8 & 255]
        if r[0] == '(':
            if low.endswith(',x)'):
                return sized('indx', 'iax', r[1:-3])
            if low.endswith('),y'):
                return [modes['indy'], val(r[1:-3]) & 255]
            if r[-1] == ')' and ('izp' in modes or 'ind' in modes):
                return sized('izp', 'ind', r[1:-1])
        if low.endswith(',x'):
            return sized('zpx', 'absx', r[:-2])
        if low.endswith(',y'):
            return sized('zpy', 'absy', r[:-2])
        return sized('zp', 'abs', r)


def assemble(text):
    """Returns {address: byte}, the names and the listing."""
    a = Assembler()
    return a.run(text), a.names, a.listing


def source(path):
    """A file with those it includes."""
    with open(path) as f:
        return re.sub(r'(?m)^(\w+:)?\s*\.include\s+"(.+)"\s*$',
                      lambda m: (m[1] or '') + '\n' + source(os.path.join(os.path.dirname(path), m[2])), f.read())


if __name__ == '__main__':
    code, names, listing = assemble(source(sys.argv[1]))
    image = bytearray([255] * 32768)
    for at, b in code.items():
        image[at - 0x8000] = b
    with open(sys.argv[2], 'wb') as f:
        f.write(image)
    if len(sys.argv) > 3:
        with open(sys.argv[3], 'w') as f:
            for pc, data, line, n in listing:
                f.write(f'{pc:04X}  {" ".join(f"{b:02X}" for b in data[:8]):24} {line}\n')
    rom = [a for a in code if a >= 0xA000]
    print(f'{len(rom)} bytes of 24576')
