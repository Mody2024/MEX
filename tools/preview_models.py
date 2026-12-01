#!/usr/bin/env python3
"""Render MEX item models to PNG previews without a Minecraft client.

This is art QA tooling: it rasterises the same JSON the game loads (element
boxes, per-element rotations, face UVs and the parent/texture chain) with a
software rasteriser, so a broken silhouette, a misplaced pivot or a wrong UV can
be caught from the repository instead of from inside a game.

Usage:
    python3 tools/preview_models.py                 # every base weapon model
    python3 tools/preview_models.py iron_spear      # one item model
    python3 tools/preview_models.py --all           # every item model

Output: build/previews/<name>.png  (git-ignored)
"""
import glob
import json
import math
import os
import struct
import sys
import zlib

ASSETS = "src/main/resources/assets/mex"
OUT = "build/previews"
SCALE = 12          # pixels per model unit
MARGIN = 2          # model units of padding
YAW = math.radians(float(os.environ.get("MEX_PREVIEW_YAW", "0")))
PITCH = math.radians(float(os.environ.get("MEX_PREVIEW_PITCH", "0")))
LIGHT = (-0.45, 0.85, 0.62)


# --------------------------------------------------------------------- PNG IO
def read_png(path):
    with open(path, "rb") as handle:
        data = handle.read()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", path
    position, width, height, bit_depth, color_type = 8, 0, 0, 0, 0
    idat = bytearray()
    palette = None
    while position < len(data):
        length = struct.unpack(">I", data[position:position + 4])[0]
        tag = data[position + 4:position + 8]
        body = data[position + 8:position + 8 + length]
        if tag == b"IHDR":
            width, height, bit_depth, color_type = struct.unpack(">IIBB", body[:10])
        elif tag == b"PLTE":
            palette = [tuple(body[i:i + 3]) for i in range(0, len(body), 3)]
        elif tag == b"IDAT":
            idat += body
        position += 12 + length
    assert bit_depth == 8, f"{path}: only 8-bit textures are supported"
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color_type]
    raw = zlib.decompress(bytes(idat))
    stride = width * channels
    rows = []
    previous = bytearray(stride)
    position = 0
    for _ in range(height):
        filter_type = raw[position]
        position += 1
        line = bytearray(raw[position:position + stride])
        position += stride
        if filter_type == 1:
            for i in range(channels, stride):
                line[i] = (line[i] + line[i - channels]) & 0xFF
        elif filter_type == 2:
            for i in range(stride):
                line[i] = (line[i] + previous[i]) & 0xFF
        elif filter_type == 3:
            for i in range(stride):
                left = line[i - channels] if i >= channels else 0
                line[i] = (line[i] + ((left + previous[i]) >> 1)) & 0xFF
        elif filter_type == 4:
            for i in range(stride):
                a = line[i - channels] if i >= channels else 0
                b = previous[i]
                c = previous[i - channels] if i >= channels else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                if pa <= pb and pa <= pc:
                    predictor = a
                elif pb <= pc:
                    predictor = b
                else:
                    predictor = c
                line[i] = (line[i] + predictor) & 0xFF
        previous = line
        rows.append(bytes(line))

    def sample(x, y):
        x = max(0, min(width - 1, int(x)))
        y = max(0, min(height - 1, int(y)))
        if color_type == 0:
            value = rows[y][x]
            return (value, value, value, 255)
        if color_type == 3:
            return palette[rows[y][x]] + (255,)
        if color_type == 4:
            value, alpha = rows[y][x * 2], rows[y][x * 2 + 1]
            return (value, value, value, alpha)
        offset = x * channels
        return (rows[y][offset], rows[y][offset + 1], rows[y][offset + 2],
                rows[y][offset + 3] if channels == 4 else 255)

    return width, height, sample


def write_png(path, width, height, pixels):
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            raw += bytes(pixels[y][x])
    def chunk(tag, body):
        payload = tag + body
        return struct.pack(">I", len(body)) + payload + struct.pack(
            ">I", zlib.crc32(payload) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(b"\x89PNG\r\n\x1a\n")
        handle.write(chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)))
        handle.write(chunk(b"IDAT", zlib.compress(bytes(raw), 9)))
        handle.write(chunk(b"IEND", b""))


# ------------------------------------------------------------------ geometry
FACE_CORNERS = {
    # name: (constant axis, value) -> the four corners in CCW order
    "north": ("z", "min"), "south": ("z", "max"),
    "west": ("x", "min"), "east": ("x", "max"),
    "down": ("y", "min"), "up": ("y", "max"),
}


def face_quad(frm, to, face):
    x0, y0, z0 = frm
    x1, y1, z1 = to
    if face == "north":
        return [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], (0, 0, -1)
    if face == "south":
        return [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], (0, 0, 1)
    if face == "west":
        return [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], (-1, 0, 0)
    if face == "east":
        return [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], (1, 0, 0)
    if face == "down":
        return [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0)
    return [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, 1, 0)


def rotate(point, origin, axis, angle_degrees):
    angle = math.radians(angle_degrees)
    ox, oy, oz = point[0] - origin[0], point[1] - origin[1], point[2] - origin[2]
    cos_a, sin_a = math.cos(angle), math.sin(angle)
    if axis == "x":
        y = oy * cos_a - oz * sin_a
        z = oy * sin_a + oz * cos_a
        x = ox
    elif axis == "y":
        x = ox * cos_a + oz * sin_a
        z = -ox * sin_a + oz * cos_a
        y = oy
    else:
        x = ox * cos_a - oy * sin_a
        y = ox * sin_a + oy * cos_a
        z = oz
    return (x + origin[0], y + origin[1], z + origin[2])


def load_model(reference, seen=None):
    seen = seen or set()
    path = f"{ASSETS}/models/{reference.split(':', 1)[1]}.json"
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    parent = data.get("parent")
    if parent and parent.startswith("mex:") and parent not in seen:
        seen.add(parent)
        parent_elements, parent_textures = load_model(parent, seen)
    else:
        parent_elements, parent_textures = [], {}
    textures = dict(parent_textures)
    textures.update(data.get("textures") or {})
    return parent_elements + (data.get("elements") or []), textures


def collect_quads(reference):
    elements, textures = load_model(reference)
    quads = []
    for element in elements:
        frm = [float(v) for v in element["from"]]
        to = [float(v) for v in element["to"]]
        rotation = element.get("rotation")
        for face_name, face in (element.get("faces") or {}).items():
            corners, normal = face_quad(frm, to, face_name)
            if rotation:
                corners = [rotate(c, rotation["origin"], rotation["axis"],
                                  rotation["angle"]) for c in corners]
                normal = rotate(normal, [0, 0, 0], rotation["axis"], rotation["angle"])
            variable = face["texture"]
            target = textures.get(variable.lstrip("#")) if variable.startswith("#") else variable
            u0, v0, u1, v1 = face["uv"]
            uvs = [(u1 / 16.0, v1 / 16.0), (u0 / 16.0, v1 / 16.0),
                   (u0 / 16.0, v0 / 16.0), (u1 / 16.0, v0 / 16.0)]
            quads.append({"corners": corners, "uvs": uvs, "normal": normal,
                          "texture": target})
    return quads


def camera(point):
    x, y, z = point[0] - 8.0, point[1] - 8.0, point[2] - 8.0
    cos_y, sin_y = math.cos(YAW), math.sin(YAW)
    x, z = x * cos_y - z * sin_y, x * sin_y + z * cos_y
    cos_p, sin_p = math.cos(PITCH), math.sin(PITCH)
    y, z = y * cos_p - z * sin_p, y * sin_p + z * cos_p
    return (x, y, z)


def render(reference, out_path, scale=SCALE):
    quads = collect_quads(reference)
    projected = []
    for quad in quads:
        points = [camera(c) for c in quad["corners"]]
        projected.append((sum(p[2] for p in points) / 4.0, points, quad))
    projected.sort(key=lambda item: item[0])

    xs = [p[0] for _d, points, _q in projected for p in points]
    ys = [p[1] for _d, points, _q in projected for p in points]
    if not xs:
        raise SystemExit(f"{reference}: no geometry")
    min_x, max_x = min(xs) - MARGIN, max(xs) + MARGIN
    min_y, max_y = min(ys) - MARGIN, max(ys) + MARGIN
    width = int((max_x - min_x) * scale) + 1
    height = int((max_y - min_y) * scale) + 1
    pixels = [[(24, 28, 34, 255) for _ in range(width)] for _ in range(height)]

    texture_cache = {}

    def texture_for(target):
        if target not in texture_cache:
            path = f"{ASSETS}/textures/{target.split(':', 1)[1]}.png"
            texture_cache[target] = read_png(path)[2]
        return texture_cache[target]

    for depth, points, quad in projected:
        normal = quad["normal"]
        light = max(0.0, sum(normal[i] * LIGHT[i] for i in range(3)))
        brightness = 0.42 + 0.58 * light
        sampler = texture_for(quad["texture"])
        corners = [((p[0] - min_x) * scale, (max_y - p[1]) * scale) for p in points]
        uvs = quad["uvs"]
        for triangle in ((0, 1, 2), (0, 2, 3)):
            indexes = list(triangle)
            (ax, ay), (bx, by), (cx, cy) = (corners[i] for i in indexes)
            denominator = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
            if abs(denominator) < 1e-9:
                continue
            for px in range(int(min(ax, bx, cx)), int(max(ax, bx, cx)) + 2):
                if px < 0 or px >= width:
                    continue
                for py in range(int(min(ay, by, cy)), int(max(ay, by, cy)) + 2):
                    if py < 0 or py >= height:
                        continue
                    w0 = ((by - cy) * (px - cx) + (cx - bx) * (py - cy)) / denominator
                    w1 = ((cy - ay) * (px - cx) + (ax - cx) * (py - cy)) / denominator
                    w2 = 1.0 - w0 - w1
                    if w0 < -1e-6 or w1 < -1e-6 or w2 < -1e-6:
                        continue
                    u = w0 * uvs[indexes[0]][0] + w1 * uvs[indexes[1]][0] + w2 * uvs[indexes[2]][0]
                    v = w0 * uvs[indexes[0]][1] + w1 * uvs[indexes[1]][1] + w2 * uvs[indexes[2]][1]
                    tex_w = 16
                    r, g, b, a = sampler(u * tex_w, v * tex_w)
                    if a < 8:
                        continue
                    pixels[py][px] = (min(255, int(r * brightness)),
                                      min(255, int(g * brightness)),
                                      min(255, int(b * brightness)), 255)
    write_png(out_path, width, height, pixels)
    return out_path, len(quads)


def main():
    arguments = sys.argv[1:]
    if arguments and arguments[0] == "--all":
        targets = [("mex:item/" + os.path.basename(p)[:-5], None)
                   for p in sorted(glob.glob(f"{ASSETS}/models/item/*.json"))]
    elif arguments:
        targets = [(f"mex:{name}" if "/" in name else f"mex:item/{name}", None)
                   for name in arguments]
    else:
        targets = [(f"mex:item/base/{os.path.basename(p)[:-5]}", None)
                   for p in sorted(glob.glob(f"{ASSETS}/models/item/base/*.json"))]
    for reference, _ in targets:
        name = reference.split("/", 1)[1].replace("/", "_")
        path, quads = render(reference, f"{OUT}/{name}.png")
        print(f"{path}  ({quads} quads)")


if __name__ == "__main__":
    main()
