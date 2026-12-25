"""The characters of the LED screen, 8 by 8 pixels each: writes screen.font, eight bytes a character, a byte a line
from the top, its lowest bit on the left.

    python3 tools/computer/font.py            write it
    python3 tools/computer/font.py show       and print the characters
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../solver/src/main/resources/io/github/bernasdzn/voltaic/solver/board/screen.font')

# lines as two digits, the highest bit on the left
PRINTED = """
! 18181818180018  " 6C6C6C          # 6C6CFE6CFE6C6C  $ 187ED87C1AFC18  % C6CC1830668600  & 78CC78766CCC76  ' 181830
( 0C18303030180C  ) 30180C0C0C1830  * 006C38FE386C00  + 0018187E181800  , 00000000001818_30  - 0000007E000000  . 00000000001818
/ 02060C183060C0  0 7CC6CED6E6C67C  1 1838781818187E  2 7CC6063C60C0FE  3 FC06063C0606FC  4 1C3C6CCCFE0C0C  5 FEC0C0FC0606FC
6 7CC0C0FCC6C67C  7 FE060C18303030  8 7CC6C67CC6C67C  9 7CC6C67E06067C  : 00181800181800  ; 00181800181830  < 0C18306030180C
= 00007E007E0000  > 30180C060C1830  ? 7CC6061C180018  @ 7CC6DEDADEC07E  A 7CC6C6FEC6C6C6  B FCC6C6FCC6C6FC  C 7EC0C0C0C0C07E
D FCC6C6C6C6C6FC  E FEC0C0FCC0C0FE  F FEC0C0FCC0C0C0  G 7EC0C0CEC6C67E  H C6C6C6FEC6C6C6  I 7E18181818187E  J 1E06060606C67C
K C6CCD8F0D8CCC6  L C0C0C0C0C0C0FE  M C6EEFED6C6C6C6  N C6E6F6DECEC6C6  O 7CC6C6C6C6C67C  P FCC6C6FCC0C0C0  Q 7CC6C6C6D6CC76
R FCC6C6FCD8CCC6  S 7EC0C07C0606FC  T 7E181818181818  U C6C6C6C6C6C67C  V C6C6C6C66C3810  W C6C6C6D6FEEEC6  X C6C66C386CC6C6
Y 6666663C181818  Z FE060C183060FE  [ 3E30303030303E  \\ 80C06030180C06  ] 7C0C0C0C0C0C7C  ^ 10386CC6000000  _ 00000000000000_FE
` 30180C00000000  a 00007C067EC67E  b C0C0FCC6C6C6FC  c 00007EC0C0C07E  d 06067EC6C6C67E  e 00007CC6FEC07E  f 1E30307C303030
g 00007EC6C67E06_7C  h C0C0FCC6C6C6C6  i 1800381818183C  j 0C001C0C0C0C0C_78  k C0C0CCD8F0D8CC  l 3818181818183C  m 0000ECFED6D6C6
n 0000FCC6C6C6C6  o 00007CC6C6C67C  p 0000FCC6C6FCC0_C0  q 00007EC6C67E06_06  r 0000DEE0C0C0C0  s 00007EC07C06FC  t 30307C3030301E
u 0000C6C6C6C67E  v 0000C6C6C66C38  w 0000C6D6D6FE6C  x 0000C66C386CC6  y 0000C6C6C67E06_7C  z 0000FE0C3860FE  { 1E18183018181E
| 18181818181818  } 7818180C181878  ~ 0000729C000000
"""
# from 176: shades, then things to play with
PICTURES = """
8800220088002200 AA55AA55AA55AA55 77FFDDFF77FFDDFF 003C7E7E7E7E3C00 003C425A5A423C00 10387CFE7C381000 66FFFFFF7E3C1800 1818FF7E3C7E6642
183C7EFF18181818 18181818FF7E3C18 103070FFFF703010 080C0EFFFF0E0C08 18183C3C7E7EFFC3 3C7EDBFF7E24425A 183C5A7E3C1824C3 187E3C7EFF181818
3C7EFFDBFFFF7E3C 3C7EE7C3C3E77E3C FF818181818181FF FFBFA3ABABBF81FF 00183C7E7E3C1800 0000183C3C180000 0000001818000000 81422418182442 81
"""


def glyphs():
    font = [[0] * 8 for _ in range(256)]
    words = PRINTED.split()
    for c, lines in zip(words[::2], words[1::2]):
        lines = lines.replace('_', '').ljust(16, '0')
        font[ord(c)] = [int(lines[i:i + 2], 16) for i in range(0, 16, 2)]
    font[127] = [0x00, 0x10, 0x28, 0x44, 0x82, 0xFE, 0, 0]
    for n in range(16):
        # a half of the cell each way by a bit: upper left, upper right, lower left, lower right
        up, low = ((n & 1) * 0xF0 | (n >> 1 & 1) * 0x0F), ((n >> 2 & 1) * 0xF0 | (n >> 3 & 1) * 0x0F)
        font[128 + n] = [up] * 4 + [low] * 4
        # lines that meet in the middle: from above, the right, below, the left
        g = [0x18 if n & 1 else 0] * 3 + [0] * 2 + [0x18 if n & 4 else 0] * 3
        mid = (0x1F if n & 2 else 0) | (0xF8 if n & 8 else 0) | (0x18 if n else 0)
        g[3] = g[4] = mid
        font[144 + n] = g
    for n in range(8):
        font[160 + n] = [0xFF if y >= 7 - n else 0 for y in range(8)]      # n + 1 lines from below
        font[168 + n] = [0xFF00 >> n + 1 & 0xFF] * 8                       # n + 1 columns from the left
    rest = ''.join(PICTURES.split())
    for i in range(0, len(rest) // 16):
        font[176 + i] = [int(rest[16 * i + j:16 * i + j + 2], 16) for j in range(0, 16, 2)]
    return font


if __name__ == '__main__':
    f = glyphs()
    with open(OUT, 'wb') as o:
        o.write(bytes(int(f'{b:08b}'[::-1], 2) for g in f for b in g))
    if sys.argv[1:] == ['show']:
        for row in range(2, 16):
            for y in range(8):
                print(' '.join(''.join('#' if f[16 * row + c][y] >> 7 - x & 1 else '.' for x in range(8)) for c in range(16)))
            print()
