# SPDX-License-Identifier: GPL-2.0-or-later
"""Xbox-style button prompts for Android (no Qt): redraw the game's inline button icons.

Second Son draws its inline button prompts from an icon font inside the language package
art/cache/lang_<language>_text.xpps. This makes a private copy of the player's own package
with the PlayStation cells replaced by the Xbox artwork in xbox_prompts/, and returns the
--mount argument that makes the game read the copy. The game folder is never written.

Atlas parsing and the 8x8 tile order follow HayatoG/iss_pc port/launcher/prompt_font.py
(identify/swizzle); the PNG decoder and area filter follow approved_prompts.py. Prompts that
are painted into world textures (graffiti, some tutorial stencils) are not changed.
"""
import hashlib
import json
import math
import os
import struct
import sys
import zlib
from pathlib import Path

VERSION = 'android-xbox-1'
ART = Path(__file__).resolve().parent / 'xbox_prompts'
# Icon-font code points -> Xbox artwork (prompt_font.ICONS with approved_prompts.XBOX_ROLES).
ICONS = {
    0xF080: 'xbox_b', 0xF081: 'xbox_x', 0xF082: 'xbox_y', 0xF083: 'xbox_a',
    0xF084: 'xbox_lb', 0xF085: 'xbox_lt', 0xF086: 'xbox_rb', 0xF087: 'xbox_rt',
    0xF088: 'xbox_menu', 0xF089: 'xbox_menu', 0xF08B: 'xbox_l3', 0xF08D: 'xbox_r3',
    0xF08E: 'xbox_a', 0xF08F: 'xbox_b', 0xF091: 'xbox_dpad_right', 0xF092: 'xbox_dpad_up',
    0xF093: 'xbox_dpad_left', 0xF094: 'xbox_dpad_down', 0xF098: 'xbox_view',
    0xF0E0: 'xbox_lb', 0xF0E1: 'xbox_lt', 0xF0E2: 'xbox_rb', 0xF0E3: 'xbox_rt',
    0xF0E4: 'xbox_l3', 0xF0E5: 'xbox_r3', 0xF0E6: 'xbox_menu',
}


def identify(data):
    """(start, w, h, cells) of the icon font's RGBA8 atlas in a KCAP package."""
    if data[:4] != b'KCAP' or len(data) < 0x98:
        raise ValueError('not a KCAP package')
    table, = struct.unpack_from('<I', data, 0x18)
    doff, dsize = struct.unpack_from('<II', data, 0x28)
    if doff + dsize > len(data) or table + 48 > len(data):
        raise ValueError('invalid package bounds')
    _, nsec, _, nitem, _, _ = struct.unpack_from('<6Q', data, table)
    if nsec > 100000 or nitem > 1000000 or table + 48 + nsec * 40 + nitem * 12 > len(data):
        raise ValueError('invalid item table')
    textures = {}
    for i in range(nitem):
        size, off, _ = struct.unpack_from('<III', data, table + 48 + nsec * 40 + i * 12)
        if size == 0x60 and off + 0x60 <= dsize:
            textures[data[doff + off + 0x48:doff + off + 0x50]] = struct.unpack_from('<4I', data, doff + off + 0x28)

    def u64(rel):
        return struct.unpack_from('<Q', data, doff + rel)[0]
    for slot in range(8):
        font = u64(0x40 + 8 * slot)
        if not 0 <= font < dsize - 0x48:
            continue
        glyphs, count = u64(font + 0x38), u64(font + 0x40)
        if not (0 < count < 4096 and glyphs + count * 32 <= dsize):
            continue
        cells = {}
        for i in range(count):
            code, x, y, w, h = struct.unpack_from('<5H', data, doff + glyphs + 32 * i)
            cells[code] = (x, y, w, h)
        if not any(c in cells for c in ICONS):
            continue
        words = textures.get(data[doff + font + 0x28:doff + font + 0x30])
        if words is None:
            continue
        base, w1, w2, w3 = words
        w, h = (w2 & 16383) + 1, ((w2 >> 14) & 16383) + 1
        if ((w1 >> 20) & 63, (w3 >> 20) & 31) != (10, 13) or w % 8 or h % 8 or base + w * h * 4 > dsize:
            continue
        return doff + base, w, h, cells
    raise ValueError('no supported icon font')


def _order(w, h):
    """Tiled byte offset of each linear (bottom-up) pixel: 8x8 tiles, Morton order inside."""
    morton = [sum(((x >> b) & 1) << (2 * b) | ((y >> b) & 1) << (2 * b + 1) for b in range(3))
              for y in range(8) for x in range(8)]
    order = [0] * (w * h)
    for y in range(h):
        row = (h - 1 - y) * w
        for x in range(w):
            order[row + x] = ((y // 8) * (w // 8) + x // 8) * 64 + morton[(y & 7) * 8 + (x & 7)]
    return order


def read_png(data):
    """Bounded RGBA8 non-interlaced PNG decoder."""
    if data[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError('not PNG')
    at = 8; packed = bytearray(); dims = None
    while at + 12 <= len(data):
        size = struct.unpack_from('>I', data, at)[0]; kind = data[at + 4:at + 8]
        part = data[at + 8:at + 8 + size]
        if kind == b'IHDR':
            w, h, depth, color, _, _, interlace = struct.unpack('>IIBBBBB', part)
            if (depth, color, interlace) != (8, 6, 0) or not (0 < w <= 2048 and 0 < h <= 2048):
                raise ValueError('expected RGBA8 PNG')
            dims = (w, h)
        elif kind == b'IDAT':
            packed.extend(part)
        elif kind == b'IEND':
            break
        at += 12 + size
    if dims is None:
        raise ValueError('incomplete PNG')
    w, h = dims; stride = w * 4
    raw = zlib.decompress(bytes(packed))
    if len(raw) != (stride + 1) * h:
        raise ValueError('PNG size')
    out = bytearray(w * h * 4); prev = bytearray(stride)
    for y in range(h):
        o = y * (stride + 1); mode = raw[o]; row = bytearray(raw[o + 1:o + 1 + stride])
        for i in range(stride):
            a = row[i - 4] if i >= 4 else 0; b = prev[i]; c = prev[i - 4] if i >= 4 else 0
            if mode == 1: v = a
            elif mode == 2: v = b
            elif mode == 3: v = (a + b) // 2
            elif mode == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                v = a if pa <= pb and pa <= pc else b if pb <= pc else c
            else: v = 0
            row[i] = (row[i] + v) & 255
        out[y * stride:(y + 1) * stride] = row; prev = row
    return w, h, out


class Artwork:
    def __init__(self):
        self.rects = json.loads((ART / 'rects.json').read_text())
        self.images = {}; self.rendered = {}

    def load(self, name):
        if name not in self.images:
            w, h, rgba = read_png((ART / (name + '.png')).read_bytes())
            x, y, cw, ch = self.rects[name]
            if not (0 <= x < x + cw <= w and 0 <= y < y + ch <= h):
                raise ValueError('asset rectangle')
            self.images[name] = (cw, ch, b''.join(rgba[((y + r) * w + x) * 4:((y + r) * w + x + cw) * 4] for r in range(ch)))
        return self.images[name]

    def render(self, name, w, h):
        """Fit into w x h with a 2-pixel transparent gutter, alpha-weighted area filter."""
        key = (name, w, h)
        if key in self.rendered:
            return self.rendered[key]
        sw, sh, src = self.load(name)
        if not (4 <= w <= 512 and 4 <= h <= 512):
            raise ValueError('glyph extent')
        scale = min((w - 4) / sw, (h - 4) / sh)
        dw = max(1, round(sw * scale)); dh = max(1, round(sh * scale))
        left = (w - dw) // 2; top = (h - dh) // 2; out = bytearray(w * h * 4)
        for y in range(dh):
            y0 = y * sh / dh; y1 = (y + 1) * sh / dh
            for x in range(dw):
                x0 = x * sw / dw; x1 = (x + 1) * sw / dw; area = (x1 - x0) * (y1 - y0)
                r = g = b = a = 0.0
                for sy in range(math.floor(y0), math.ceil(y1)):
                    wy = min(y1, sy + 1) - max(y0, sy)
                    for sx in range(math.floor(x0), math.ceil(x1)):
                        i = (sy * sw + sx) * 4; wa = wy * (min(x1, sx + 1) - max(x0, sx)) * src[i + 3]
                        r += src[i] * wa; g += src[i + 1] * wa; b += src[i + 2] * wa; a += wa
                alpha = round(a / area)
                if alpha:
                    j = ((y + top) * w + x + left) * 4
                    out[j] = min(255, round(r / a)); out[j + 1] = min(255, round(g / a))
                    out[j + 2] = min(255, round(b / a)); out[j + 3] = alpha
        self.rendered[key] = bytes(out)
        return self.rendered[key]


def patch(data):
    """The package with the icon cells redrawn, and how many cells changed."""
    start, w, h, cells = identify(data)
    order = _order(w, h)
    tiled = data[start:start + w * h * 4]
    atlas = bytearray(w * h * 4)
    for linear, t in enumerate(order):
        atlas[linear * 4:linear * 4 + 4] = tiled[t * 4:t * 4 + 4]
    art = Artwork(); count = 0
    for code, name in ICONS.items():
        if code not in cells:
            continue
        x, y, cw, ch = cells[code]
        if not cw or not ch or x + cw > w or y + ch > h:
            continue
        glyph = art.render(name, cw, ch)
        for row in range(ch):
            atlas[((y + row) * w + x) * 4:((y + row) * w + x + cw) * 4] = glyph[row * cw * 4:(row + 1) * cw * 4]
        count += 1
    out = bytearray(data); body = bytearray(w * h * 4)
    for linear, t in enumerate(order):
        body[t * 4:t * 4 + 4] = atlas[linear * 4:linear * 4 + 4]
    out[start:start + w * h * 4] = body
    return bytes(out), count


def build(game, user, language_token):
    """['--mount', '/app0/art/cache/<pkg>=<copy>'] or [] (original prompts kept)."""
    cache = Path(game) / 'art/cache'
    source = next((cache / f'lang_{language_token}_text{ext}' for ext in ('.xpps', '.xpp')
                   if (cache / f'lang_{language_token}_text{ext}').is_file()), None)
    if source is None:
        print(f'Xbox prompts: no lang_{language_token}_text package; PlayStation prompts kept', flush=True)
        return []
    stat = source.stat()
    key = hashlib.sha256(f'{VERSION}|{source.resolve()}|{stat.st_size}|{stat.st_mtime_ns}'.encode()).hexdigest()[:24]
    folder = Path(user) / 'xbox-prompts'; folder.mkdir(parents=True, exist_ok=True)
    dest = folder / (key + '-' + source.name)
    if not dest.is_file() or dest.stat().st_size != stat.st_size:
        try:
            data, count = patch(source.read_bytes())
        except (OSError, ValueError, struct.error, zlib.error) as error:
            print(f'Xbox prompts: PlayStation prompts kept ({error})', flush=True)
            return []
        for old in folder.iterdir():
            if old.name.endswith(source.name) and old != dest:
                old.unlink(missing_ok=True)
        part = dest.with_name(dest.name + '.part'); part.write_bytes(data); os.replace(part, dest)
        print(f'Xbox prompts: {count} icons redrawn in {source.name}', flush=True)
    if len(os.fsencode(str(dest.resolve()))) >= 512:
        return []
    return ['--mount', f'/app0/art/cache/{source.name}={dest.resolve()}']


if __name__ == '__main__':
    print(build(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else 'english'))
