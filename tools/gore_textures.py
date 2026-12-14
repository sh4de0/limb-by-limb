"""Generates the mod's original gore textures (pixel art, nothing copied from the game).

    python tools/gore_textures.py

Writes, under src/main/resources/assets/limbbylimb/textures/entity/:
  gore.png            64x64 atlas of the torn-limb and spine materials (tiles listed in TILES, read by
                      client.gore.GoreMaterial: keep both in step)
  blood_splatter.png  64x32: eight 16x16 splatters (top row: round splats, bottom row: splashes
                      and smears) for the blood that lands on blocks, and a column of drips

Deterministic: the same script always writes the same pixels.
"""

import math
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "limbbylimb",
                   "textures", "entity")

# Tiles of gore.png: name -> (u, v, width, height), in texels.
TILES = {
    "flesh": (0, 0, 32, 16),
    "flesh_dark": (32, 0, 32, 16),
    "fat": (0, 16, 16, 16),
    "sinew": (16, 16, 16, 16),
    "bone": (32, 16, 16, 16),
    "marrow": (48, 16, 16, 16),
    "blood": (0, 32, 16, 16),
    "clot": (16, 32, 16, 16),
    "wound_edge": (32, 32, 16, 16),
    "vertebra": (48, 32, 16, 16),
    "disc": (0, 48, 16, 16),
    "cavity": (16, 48, 16, 16),
}


def hexrgb(value):
    value = value.lstrip("#")
    return np.array([int(value[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


def palette(colors, t):
    """Picks along a list of colours by t in [0, 1] (array), with no blending: pixel art steps."""
    colors = [hexrgb(c) for c in colors]
    index = np.clip((t * len(colors)).astype(int), 0, len(colors) - 1)
    out = np.zeros(t.shape + (3,))
    for i, color in enumerate(colors):
        out[index == i] = color
    return out


def smooth_noise(rng, height, width, cell):
    """Value noise: random values on a coarse grid, bilinearly blended, wrapped."""
    gh, gw = max(1, height // cell), max(1, width // cell)
    grid = rng.random((gh + 1, gw + 1))
    grid[-1, :] = grid[0, :]
    grid[:, -1] = grid[:, 0]
    ys = np.linspace(0, gh, height, endpoint=False)
    xs = np.linspace(0, gw, width, endpoint=False)
    y0 = ys.astype(int)
    x0 = xs.astype(int)
    fy = (ys - y0)[:, None]
    fx = (xs - x0)[None, :]
    a = grid[y0][:, x0]
    b = grid[y0][:, x0 + 1]
    c = grid[y0 + 1][:, x0]
    d = grid[y0 + 1][:, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def fibers(rng, height, width, horizontal=True):
    """Muscle fibres: rows (or columns) of slowly varying shade, a few darker grooves."""
    length, across = (width, height) if horizontal else (height, width)
    lines = np.zeros((across, length))
    for i in range(across):
        base = rng.random() * 0.5 + 0.25
        drift = np.cumsum(rng.normal(0, 0.08, length))
        lines[i] = base + drift - drift.mean()
        if rng.random() < 0.3:
            lines[i] -= 0.35
    return lines if horizontal else lines.T


def sprinkle(img, rng, mask_prob, color, region=None):
    h, w, _ = img.shape
    spots = rng.random((h, w)) < mask_prob
    if region is not None:
        spots &= region
    img[spots] = hexrgb(color)


def flesh_tile(rng, width, height, dark):
    tone = 0.55 * fibers(rng, height, width) + 0.45 * smooth_noise(rng, height, width, 4)
    tone = np.clip(tone, 0, 0.999)
    if dark:
        colors = ["#3d0508", "#55080c", "#6a0d12", "#7e1318", "#93191e"]
    else:
        colors = ["#5c090d", "#7a1016", "#951a1f", "#ad2327", "#c4302f", "#d4483f"]
    img = palette(colors, tone)
    # Pinkish sinew threads across the fibres, glossy wet highlights, dark clotted pits.
    for _ in range(2 if dark else 3):
        y = rng.integers(0, height)
        x0 = rng.integers(0, width - 6)
        img[y, x0:x0 + rng.integers(3, 7)] = hexrgb("#d98a86" if not dark else "#a8524f")
    sprinkle(img, rng, 0.035, "#ef8f86" if not dark else "#c25a55", tone > 0.6)
    sprinkle(img, rng, 0.012, "#ffd0c8", tone > 0.75)
    sprinkle(img, rng, 0.05, "#3a0306", tone < 0.25)
    return img


def fat_tile(rng, size):
    tone = smooth_noise(rng, size, size, 3)
    img = palette(["#a3402e", "#c9785a", "#dca878", "#e9c88e", "#f2dba6"], tone)
    sprinkle(img, rng, 0.08, "#9e1a1f", tone < 0.45)
    sprinkle(img, rng, 0.04, "#fff1c9", tone > 0.7)
    return img


def sinew_tile(rng, size):
    tone = 0.6 * fibers(rng, size, size, horizontal=False) + 0.4 * smooth_noise(rng, size, size, 4)
    img = palette(["#9c4a4a", "#c27a77", "#d9a19b", "#ecc7bf", "#f7e4dc"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.05, "#a3242a")
    return img


def bone_tile(rng, size):
    tone = 0.5 * fibers(rng, size, size, horizontal=False) + 0.5 * smooth_noise(rng, size, size, 4)
    img = palette(["#a89874", "#c4b58f", "#d8cba7", "#e6dcbf", "#f1ead4"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.03, "#8a7a5a")
    # Blood smeared on the bone, mostly towards one end (the flesh it comes out of).
    smear = smooth_noise(rng, size, size, 3) + np.linspace(0.35, -0.45, size)[:, None]
    img[smear > 0.85] = hexrgb("#8e1a1c")
    img[(smear > 0.78) & (smear <= 0.85)] = hexrgb("#b4524a")
    return img


def marrow_tile(rng, size):
    c = (size - 1) / 2.0
    yy, xx = np.mgrid[0:size, 0:size]
    r = np.sqrt((xx - c) ** 2 + (yy - c) ** 2)
    angle = np.arctan2(yy - c, xx - c)
    jag = 1.0 + 0.9 * np.sin(angle * 5 + rng.random() * 6) * (rng.random((size, size)) > 0.4)
    inner = c - 1.7 - jag * 0.5
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#3e0d08", "#5a170e", "#7a2a17", "#9a4228", "#b8664a"], np.clip(tone, 0, 0.999))
    ring = r > inner
    bone = palette(["#bfae86", "#d8cba7", "#ebe2c8"], np.clip(smooth_noise(rng, size, size, 3), 0, 0.999))
    img[ring] = bone[ring]
    img[(r > inner - 0.9) & ~ring] = hexrgb("#c79a7a")
    sprinkle(img, rng, 0.08, "#2a0604", ~ring)
    return img


def blood_tile(rng, size, colors, gloss):
    tone = smooth_noise(rng, size, size, 4)
    img = palette(colors, np.clip(tone, 0, 0.999))
    sprinkle(img, rng, gloss, "#c8423e", tone > 0.65)
    return img


def wound_edge_tile(rng, size):
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#6d0b10", "#8f1418", "#ac1f22", "#c22e2c"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.06, "#e7a07f", tone > 0.6)
    return img


def vertebra_tile(rng, size):
    """Spongy bone of a vertebra: pale, pitted, ridged across, streaked with blood."""
    tone = 0.45 * fibers(rng, size, size) + 0.55 * smooth_noise(rng, size, size, 3)
    img = palette(["#9c8462", "#b9a37c", "#cfbd97", "#e0d3b2", "#ece3cb"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#8a6f50")
    sprinkle(img, rng, 0.03, "#6b5238", tone < 0.35)
    for y in range(0, size, 5):
        img[y, rng.random(size) < 0.6] = hexrgb("#a88f6a")
    smear = smooth_noise(rng, size, size, 3) + np.linspace(-0.4, 0.3, size)[None, :]
    img[smear > 0.82] = hexrgb("#8a1a1b")
    img[(smear > 0.74) & (smear <= 0.82)] = hexrgb("#b0574c")
    return img


def disc_tile(rng, size):
    """The disc between two vertebrae: glossy, bluish white cartilage in rings, pink at the rim."""
    c = (size - 1) / 2.0
    yy, xx = np.mgrid[0:size, 0:size]
    ring = np.sqrt((xx - c) ** 2 + ((yy - c) * 1.6) ** 2) / c
    tone = np.clip(0.65 - 0.35 * ring + 0.25 * smooth_noise(rng, size, size, 3), 0, 0.999)
    img = palette(["#c49a98", "#d9c3c0", "#e5dcd8", "#eef0ef", "#f6fbfb"], tone)
    sprinkle(img, rng, 0.05, "#ffffff", tone > 0.6)
    sprinkle(img, rng, 0.04, "#b4524a", tone < 0.3)
    return img


def cavity_tile(rng, size):
    """The hole the spine left: dark, wet, clotted."""
    tone = smooth_noise(rng, size, size, 3)
    img = palette(["#120102", "#1d0203", "#2a0405", "#3a0607", "#4f0a0b"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.03, "#7a1214", tone > 0.6)
    return img


def write_gore():
    rng = np.random.default_rng(1337)
    atlas = np.zeros((64, 64, 4), dtype=np.uint8)

    def put(name, rgb):
        u, v, w, h = TILES[name]
        atlas[v:v + h, u:u + w, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
        atlas[v:v + h, u:u + w, 3] = 255

    put("flesh", flesh_tile(rng, 32, 16, dark=False))
    put("flesh_dark", flesh_tile(rng, 32, 16, dark=True))
    put("fat", fat_tile(rng, 16))
    put("sinew", sinew_tile(rng, 16))
    put("bone", bone_tile(rng, 16))
    put("marrow", marrow_tile(rng, 16))
    put("blood", blood_tile(rng, 16, ["#4f0407", "#640609", "#7a0b0d", "#8c1012"], 0.06))
    put("clot", blood_tile(rng, 16, ["#240203", "#330405", "#430608", "#52090b"], 0.015))
    put("wound_edge", wound_edge_tile(rng, 16))
    put("vertebra", vertebra_tile(rng, 16))
    put("disc", disc_tile(rng, 16))
    put("cavity", cavity_tile(rng, 16))
    Image.fromarray(atlas, "RGBA").save(os.path.join(OUT, "gore.png"))


def splat(rng, size, blobs, spread, satellites, stretch=1.0, angle=0.0):
    """One splatter: overlapping round blobs around the centre, a few loose droplets."""
    yy, xx = np.mgrid[0:size, 0:size].astype(float)
    c = (size - 1) / 2.0
    ca, sa = math.cos(angle), math.sin(angle)
    u = ((xx - c) * ca + (yy - c) * sa) / stretch
    v = -(xx - c) * sa + (yy - c) * ca
    field = np.zeros((size, size))
    for _ in range(blobs):
        bx, by = rng.normal(0, spread, 2)
        radius = rng.uniform(1.6, 3.4)
        field = np.maximum(field, 1.0 - np.sqrt((u - bx) ** 2 + (v - by) ** 2) / radius)
    for _ in range(satellites):
        distance = rng.uniform(4.5, 7.0)
        theta = rng.uniform(0, 2 * math.pi)
        bx, by = distance * math.cos(theta) * stretch, distance * math.sin(theta)
        radius = rng.uniform(0.6, 1.2)
        field = np.maximum(field, 1.0 - np.sqrt((u - bx / stretch) ** 2 + (v - by) ** 2) / radius)
    inside = field > 0
    edge = inside & (field < 0.28)
    out = np.zeros((size, size, 4))
    out[inside, :3] = hexrgb("#5a0407")
    out[inside, 3] = 235
    out[edge, :3] = hexrgb("#7d0b0d")
    out[edge, 3] = 220
    gloss = inside & ~edge & (rng.random((size, size)) < 0.06)
    out[gloss, :3] = hexrgb("#a8221f")
    return out


def drips(rng, width, height):
    """Blood run down a surface: a smear at the top and a few drips of different lengths."""
    out = np.zeros((height, width, 4))
    top = rng.integers(2, 4)
    out[:top, :, :3] = hexrgb("#6a070a")
    out[:top, :, 3] = 225
    for x in range(width):
        if rng.random() < 0.55:
            length = int(rng.integers(top + 5, height + 1))
            out[top:length, x, :3] = hexrgb("#610609")
            out[top:length, x, 3] = 225
            out[length - 1, x, :3] = hexrgb("#4a0306")
    out[0, rng.random(width) < 0.3, 3] = 0
    return out


def write_splatter():
    rng = np.random.default_rng(4242)
    sheet = np.zeros((32, 64, 4))
    for i in range(4):
        sheet[0:16, i * 16:(i + 1) * 16] = splat(rng, 16, blobs=4 + i, spread=1.2 + 0.3 * i, satellites=2 + i)
    for i in range(3):
        sheet[16:32, i * 16:(i + 1) * 16] = splat(rng, 16, blobs=5, spread=1.0, satellites=3 + i,
                                                stretch=1.7 + 0.2 * i, angle=rng.uniform(0, math.pi))
    sheet[16:32, 48:56] = drips(rng, 8, 16)
    sheet[16:32, 56:64] = drips(rng, 8, 16)
    Image.fromarray(np.clip(sheet, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, "blood_splatter.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    write_gore()
    write_splatter()
