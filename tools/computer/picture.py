"""What the screen shows, as a picture: python3 picture.py screen out.png columns rows [pixels a dot]

`screen` is what sim65 -s wrote: the characters, a byte each, then their colours."""
import sys

from PIL import Image

import font

SHADES = [[(255 if c & 8 else 176) if c >> b & 1 else (70 if c == 8 else 13) for b in (2, 1, 0)] for c in range(16)]


def picture(data, columns, rows, dot=2):
    image = Image.new('RGB', (8 * columns, 8 * rows))
    put, glyphs = image.load(), font.glyphs()
    for r in range(rows):
        for c in range(columns):
            sign, colour = data[r * columns + c], data[(rows + r) * columns + c]
            for y, line in enumerate(glyphs[sign]):
                for x in range(8):
                    put[8 * c + x, 8 * r + y] = tuple(SHADES[colour & 15 if line >> 7 - x & 1 else colour >> 4])
    return image.resize((image.width * dot, image.height * dot), Image.NEAREST)


if __name__ == '__main__':
    with open(sys.argv[1], 'rb') as f:
        picture(f.read(), int(sys.argv[3]), int(sys.argv[4]), int((sys.argv[5:] or [2])[0])).save(sys.argv[2])
