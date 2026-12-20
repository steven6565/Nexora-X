#!/usr/bin/env python3
"""Pure-Python anti-aliased generator for Nexora X launcher icons and brand logo."""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
OUT_RES = os.path.join(ROOT, "resources")

SIZES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}


def write_png(path: str, w: int, h: int, pixels: bytes) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    raw = bytearray()
    stride = w * 4
    for y in range(h):
        raw.append(0)
        raw.extend(pixels[y * stride : (y + 1) * stride])

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def dist_segment(px: float, py: float, x1: float, y1: float, x2: float, y2: float) -> float:
    dx, dy = x2 - x1, y2 - y1
    if dx == 0 and dy == 0:
        return math.hypot(px - x1, py - y1)
    t = max(0.0, min(1.0, ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - (x1 + t * dx), py - (y1 + t * dy))


def blend(bg, fg, alpha: float):
    a = max(0.0, min(1.0, alpha))
    return (
        bg[0] * (1 - a) + fg[0] * a,
        bg[1] * (1 - a) + fg[1] * a,
        bg[2] * (1 - a) + fg[2] * a,
    )


def hex_sdf(px: float, py: float, r: float) -> float:
    # Pointy-top hexagon signed distance
    kx, ky, kz = -0.866025404, 0.5, 0.577350269
    px, py = abs(px), abs(py)
    dot = min(0.0, kx * px + ky * py)
    px -= 2.0 * dot * kx
    py -= 2.0 * dot * ky
    px -= max(-kz * r, min(kz * r, px))
    py -= r
    return math.copysign(math.hypot(px, py), py)


def render_icon(size: int, round_mask: bool = False) -> bytes:
    out = bytearray(size * size * 4)
    cx = cy = size * 0.5
    s = size / 108.0

    # Segment coordinates in 108x108 space
    n_segs = [
        (34, 73, 34, 35),
        (34, 35, 62, 73),
        (62, 73, 62, 35),
    ]
    x_segs = [
        (68, 40, 80, 68),
        (80, 40, 68, 68),
    ]

    for y in range(size):
        for x in range(size):
            px = (x + 0.5) / s
            py = (y + 0.5) / s
            rx = px - 54.0
            ry = py - 54.0
            radial = math.hypot(rx, ry)

            # Deep obsidian base with subtle emerald radial halo
            halo = max(0.0, 1.0 - radial / 58.0) ** 2.2
            col = (
                5.0 + halo * 14.0,
                8.0 + halo * 48.0,
                6.0 + halo * 22.0,
            )

            # Outer hexagon border + glow
            d_hex = hex_sdf(rx, ry, 40.0)
            if d_hex < 0:
                col = blend(col, (10.0, 22.0, 15.0), 0.72)
            glow = math.exp(-abs(d_hex) * 0.34)
            col = blend(col, (34.0, 255.0, 102.0), glow * 0.36)
            stroke = max(0.0, min(1.0, 1.8 - abs(d_hex)))
            col = blend(col, (34.0, 255.0, 102.0), stroke * 0.95)

            # Inner thin hexagon
            d_inner = abs(hex_sdf(rx, ry, 33.5))
            inner_a = max(0.0, min(1.0, 0.9 - d_inner))
            col = blend(col, (80.0, 255.0, 145.0), inner_a * 0.28)

            # Stylized N
            d_n = min(dist_segment(px, py, *seg) for seg in n_segs)
            n_glow = math.exp(-max(0.0, d_n - 2.6) * 0.45)
            col = blend(col, (34.0, 255.0, 102.0), n_glow * 0.40)
            n_core = max(0.0, min(1.0, 3.3 - d_n))
            col = blend(col, (124.0, 255.0, 171.0), n_core * 0.98)

            # Stylized X
            d_x = min(dist_segment(px, py, *seg) for seg in x_segs)
            x_glow = math.exp(-max(0.0, d_x - 1.8) * 0.5)
            col = blend(col, (0.0, 230.0, 118.0), x_glow * 0.35)
            x_core = max(0.0, min(1.0, 2.35 - d_x))
            col = blend(col, (220.0, 255.0, 232.0), x_core * 0.95)

            # Masking for round or rounded-square icon
            alpha = 1.0
            if round_mask:
                alpha = max(0.0, min(1.0, (51.5 - radial) * s * 0.9))
            else:
                q = max(abs(rx) - 38.0, 0.0), max(abs(ry) - 38.0, 0.0)
                rr = math.hypot(q[0], q[1]) - 13.0
                alpha = max(0.0, min(1.0, -rr * s * 0.9))

            idx = (y * size + x) * 4
            out[idx] = int(max(0, min(255, col[0])))
            out[idx + 1] = int(max(0, min(255, col[1])))
            out[idx + 2] = int(max(0, min(255, col[2])))
            out[idx + 3] = int(max(0, min(255, alpha * 255.0)))
    return bytes(out)


def main():
    for folder, sz in SIZES.items():
        write_png(os.path.join(RES, folder, "ic_launcher.png"), sz, sz, render_icon(sz, False))
        write_png(os.path.join(RES, folder, "ic_launcher_round.png"), sz, sz, render_icon(sz, True))
    write_png(os.path.join(OUT_RES, "nexora-x-logo.png"), 512, 512, render_icon(512, False))

    svg = '''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">
  <rect width="108" height="108" rx="22" fill="#050806"/>
  <polygon points="54,10 89,30 89,78 54,98 19,78 19,30" fill="#0B1610" stroke="#22FF66" stroke-width="3.2"/>
  <polygon points="54,18 82,34 82,74 54,90 26,74 26,34" fill="none" stroke="#22FF66" stroke-opacity="0.3" stroke-width="1.4"/>
  <path d="M34 73 L34 35 L62 73 L62 35" fill="none" stroke="#22FF66" stroke-width="6.2" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M68 40 L80 68 M80 40 L68 68" fill="none" stroke="#C8FFE0" stroke-width="4.4" stroke-linecap="round"/>
</svg>
'''
    os.makedirs(OUT_RES, exist_ok=True)
    with open(os.path.join(OUT_RES, "nexora-x-logo.svg"), "w", encoding="utf-8") as f:
        f.write(svg)
    print("Generated Nexora X launcher icons and logo assets.")


if __name__ == "__main__":
    main()
