#!/usr/bin/env python3
"""Turns Galmuri's BDF files into the small bitmap files PixelFont reads.

    tools/font.py <folder with Galmuri11.bdf, Galmuri11-Bold.bdf, Galmuri9.bdf>

A file is gzip over: int count, then per glyph char code, byte advance, left, top (rows above the baseline),
width, rows, and each row as 16 bits with the leftmost pixel highest. Ideographs are left out.
"""
import gzip, pathlib, struct, sys

source = pathlib.Path(sys.argv[1])
target = pathlib.Path(__file__).parent.parent / 'src/main/resources/assets/mcutil/font'
for name in ('Galmuri11', 'Galmuri11-Bold', 'Galmuri9'):
    glyphs, rows = [], None
    for line in (source / f'{name}.bdf').read_text('utf-8').splitlines():
        word, _, rest = line.partition(' ')
        if word == 'ENCODING': code = int(rest)
        elif word == 'DWIDTH': advance = int(rest.split()[0])
        elif word == 'BBX': width, height, left, down = map(int, rest.split())
        elif word == 'BITMAP': rows = []
        elif word == 'ENDCHAR':
            if code < 0x10000 and not 0x3400 <= code < 0xA000 and not 0xE000 <= code < 0xFB00 and width <= 16:
                bits = [int(row, 16) << 16 >> len(row) * 4 for row in rows]
                glyphs.append(struct.pack('>H5b', code, advance, left, height + down, width, height) + struct.pack(f'>{height}H', *bits))
            rows = None
        elif rows is not None: rows.append(line)
    data = gzip.compress(struct.pack('>i', len(glyphs)) + b''.join(glyphs), 9, mtime=0)
    (target / f'{name.lower()}.glyphs').write_bytes(data)
    print(name, len(glyphs), 'glyphs', len(data), 'bytes')
