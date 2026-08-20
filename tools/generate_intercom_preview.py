import base64
import io
import json
import math
import uuid
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "outputs"
OUT.mkdir(parents=True, exist_ok=True)

palette = {
    "olive": (66, 76, 57, 255),
    "olive_light": (93, 105, 78, 255),
    "rubber": (29, 34, 30, 255),
    "black": (13, 17, 15, 255),
    "screen": (91, 177, 164, 255),
    "screen_light": (158, 235, 211, 255),
    "button": (130, 139, 117, 255),
    "orange": (198, 117, 38, 255),
    "red": (224, 64, 43, 255),
    "metal": (111, 120, 106, 255),
}

# A material-specific 128 px atlas. Every tile has its own surface treatment;
# no diagonal stroke is used anywhere, avoiding the seam seen in the first draft.
TILE = 32
ATLAS = 128
tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
td = ImageDraw.Draw(tex)
swatches = {}

def scale_color(color, factor):
    return tuple(max(0, min(255, round(c * factor))) for c in color[:3]) + (255,)

def blend_color(a, b, amount):
    return tuple(round(a[i] * (1.0 - amount) + b[i] * amount) for i in range(3)) + (255,)

def paint_soft_gradient(x, y, color, top=1.08, bottom=0.90, centre_light=0.04):
    """Low-noise vertical gradient with a restrained centre highlight."""
    for py in range(TILE):
        vertical = top + (bottom - top) * py / (TILE - 1)
        for px in range(TILE):
            centre = max(0.0, 1.0 - abs(px - 15.5) / 15.5) * centre_light
            tex.putpixel((x + px, y + py), scale_color(color, vertical + centre))

for index, (name, color) in enumerate(palette.items()):
    x = (index % 4) * TILE
    y = (index // 4) * TILE
    swatches[name] = [x, y, x + TILE, y + TILE]

    if name == "olive":
        # Painted armour: broad gradient, recessed borders, panel seams and tiny chips.
        paint_soft_gradient(x, y, color, 1.13, 0.84, 0.075)
        edge = scale_color(color, 0.66)
        hi = scale_color(color, 1.26)
        mid = scale_color(color, 0.94)
        td.rectangle((x, y, x + 31, y + 31), outline=edge)
        td.line((x + 1, y + 1, x + 30, y + 1), fill=hi)
        td.line((x + 7, y + 3, x + 7, y + 27), fill=mid)
        td.line((x + 22, y + 5, x + 22, y + 29), fill=edge)
        td.line((x + 2, y + 15, x + 29, y + 15), fill=edge)
        td.rectangle((x + 10, y + 6, x + 16, y + 8), fill=scale_color(color, 1.15))
        td.rectangle((x + 24, y + 21, x + 28, y + 22), fill=scale_color(color, 0.73))
        td.point((x + 4, y + 5), fill=hi)
        td.point((x + 27, y + 26), fill=edge)
    elif name == "olive_light":
        # Front armour: cleaner stepped highlights, deliberately different from the housing.
        paint_soft_gradient(x, y, color, 1.16, 0.88, 0.10)
        edge = scale_color(color, 0.72)
        hi = scale_color(color, 1.22)
        td.rectangle((x, y, x + 31, y + 31), outline=edge)
        td.rectangle((x + 3, y + 3, x + 28, y + 12), outline=scale_color(color, 1.10))
        td.rectangle((x + 5, y + 17, x + 26, y + 27), outline=scale_color(color, 0.84))
        td.line((x + 4, y + 14, x + 18, y + 14), fill=hi)
        td.line((x + 20, y + 15, x + 28, y + 15), fill=edge)
        td.rectangle((x + 8, y + 21, x + 13, y + 22), fill=scale_color(color, 1.12))
    elif name == "rubber":
        # Antenna/knob rubber stays nearly uniform, with only shallow moulding ridges.
        paint_soft_gradient(x, y, color, 1.025, 0.955, 0.008)
        edge = scale_color(color, 0.82)
        hi = scale_color(color, 1.08)
        td.rectangle((x, y, x + 31, y + 31), outline=edge)
        for px in (5, 11, 17, 23, 29):
            td.line((x + px, y + 3, x + px, y + 28), fill=edge)
            if px < 29:
                td.line((x + px + 1, y + 3, x + px + 1, y + 28), fill=hi)
    elif name == "black":
        # Matte black recesses: very restrained variation and squared edge wear.
        paint_soft_gradient(x, y, color, 1.04, 0.91, 0.01)
        td.rectangle((x, y, x + 31, y + 31), outline=scale_color(color, 0.68))
        td.line((x + 2, y + 2, x + 29, y + 2), fill=scale_color(color, 1.13))
        td.rectangle((x + 5, y + 24, x + 10, y + 25), fill=scale_color(color, 1.08))
    elif name == "screen":
        # LCD glass: cool luminous gradient, scan lines and rectangular reflections.
        paint_soft_gradient(x, y, color, 1.24, 0.66, 0.16)
        frame = scale_color(color, 0.43)
        glow = scale_color(color, 1.42)
        td.rectangle((x, y, x + 31, y + 31), outline=frame)
        td.rectangle((x + 2, y + 2, x + 29, y + 29), outline=scale_color(color, 0.78))
        for py in (8, 13, 18, 23):
            td.line((x + 3, y + py, x + 28, y + py), fill=scale_color(color, 0.88))
        td.rectangle((x + 5, y + 5, x + 19, y + 7), fill=glow)
        td.rectangle((x + 21, y + 9, x + 27, y + 10), fill=scale_color(color, 1.18))
    elif name == "screen_light":
        # Sharp LCD reflection strip, kept separate from the base screen material.
        paint_soft_gradient(x, y, color, 1.13, 0.82, 0.05)
        td.rectangle((x, y, x + 31, y + 31), outline=scale_color(color, 0.78))
        td.rectangle((x + 2, y + 5, x + 29, y + 10), fill=scale_color(color, 1.18))
        td.rectangle((x + 5, y + 12, x + 21, y + 15), fill=scale_color(color, 1.05))
        td.line((x + 4, y + 25, x + 27, y + 25), fill=scale_color(color, 0.76))
    elif name == "button":
        # Keycaps receive a conventional top/left highlight and lower/right shadow.
        paint_soft_gradient(x, y, color, 1.11, 0.87, 0.05)
        hi = scale_color(color, 1.28)
        edge = scale_color(color, 0.60)
        td.rectangle((x, y, x + 31, y + 31), outline=edge)
        td.line((x + 2, y + 2, x + 29, y + 2), fill=hi)
        td.line((x + 2, y + 2, x + 2, y + 29), fill=hi)
        td.line((x + 2, y + 29, x + 29, y + 29), fill=edge)
        td.line((x + 29, y + 2, x + 29, y + 29), fill=edge)
        td.rectangle((x + 9, y + 11, x + 22, y + 19), outline=scale_color(color, 0.91))
    elif name == "orange":
        # Push-to-talk key: warm centre highlight with a dark protective rim.
        paint_soft_gradient(x, y, color, 1.22, 0.73, 0.09)
        td.rectangle((x, y, x + 31, y + 31), outline=scale_color(color, 0.55))
        td.rectangle((x + 3, y + 3, x + 28, y + 28), outline=scale_color(color, 1.20))
        td.rectangle((x + 8, y + 10, x + 23, y + 17), fill=scale_color(color, 1.13))
        td.line((x + 9, y + 22, x + 22, y + 22), fill=scale_color(color, 0.67))
    elif name == "red":
        # Emergency key: clean warning red with a compact central highlight.
        paint_soft_gradient(x, y, color, 1.18, 0.69, 0.06)
        td.rectangle((x, y, x + 31, y + 31), outline=scale_color(color, 0.51))
        td.rectangle((x + 4, y + 4, x + 27, y + 27), outline=scale_color(color, 1.17))
        td.rectangle((x + 9, y + 8, x + 22, y + 12), fill=scale_color(color, 1.25))
    elif name == "metal":
        # Belt clip/speaker metal: layered horizontal brushed finish.
        paint_soft_gradient(x, y, color, 1.17, 0.77, 0.07)
        edge = scale_color(color, 0.58)
        td.rectangle((x, y, x + 31, y + 31), outline=edge)
        for py, factor, left, right in (
                (5, 1.28, 3, 27), (9, 0.76, 8, 30), (14, 1.17, 2, 20),
                (19, 0.70, 11, 28), (24, 1.12, 4, 25), (27, 0.77, 1, 17)):
            td.line((x + left, y + py, x + right, y + py), fill=scale_color(color, factor))
buf = io.BytesIO()
tex.save(buf, "PNG")
png_bytes = buf.getvalue()
texture_source = "data:image/png;base64," + base64.b64encode(png_bytes).decode("ascii")
(OUT / "Military-Intercom-Texture.png").write_bytes(png_bytes)

elements = []
children = []

def add_box(name, xyz0, xyz1, material, rotation=None):
    eid = str(uuid.uuid4())
    face = {"uv": swatches[material], "texture": 0}
    element = {
        "name": name,
        "box_uv": False,
        "render_order": "default",
        "locked": False,
        "export": True,
        "scope": 0,
        "allow_mirror_modeling": True,
        "from": list(xyz0),
        "to": list(xyz1),
        "autouv": 0,
        "color": 0,
        "origin": [(xyz0[0]+xyz1[0])/2, (xyz0[1]+xyz1[1])/2, (xyz0[2]+xyz1[2])/2],
        "faces": {side: dict(face) for side in ("north", "east", "south", "west", "up", "down")},
        "type": "cube",
        "uuid": eid,
    }
    if rotation:
        element["rotation"] = rotation
    elements.append(element)
    children.append(eid)

# Rugged central housing and battery.
add_box("Rugged main housing", (-4.0, 0.0, -2.5), (4.0, 12.0, 2.5), "olive")
add_box("Raised front panel", (-3.55, 2.0, -3.05), (3.55, 11.45, -2.45), "olive_light")
add_box("Lower battery", (-3.65, -2.4, -2.25), (3.65, 1.35, 2.25), "rubber")
add_box("Left protective rail", (-4.65, 0.65, -2.7), (-3.85, 11.35, 2.7), "rubber")
add_box("Right protective rail", (3.85, 0.65, -2.7), (4.65, 11.35, 2.7), "rubber")
add_box("Top armored shoulder", (-3.8, 11.7, -2.35), (3.8, 13.2, 2.35), "olive")

# Display assembly.
add_box("Display black bezel", (-3.05, 7.55, -3.55), (3.05, 11.25, -2.95), "black")
add_box("Backlit LCD", (-2.6, 8.05, -3.72), (2.6, 10.75, -3.48), "screen")
add_box("LCD highlight", (-2.25, 10.0, -3.82), (1.55, 10.35, -3.62), "screen_light")

# Speaker inset and seven physical grille bars.
add_box("Speaker recess", (-3.0, 2.55, -3.42), (3.0, 7.1, -2.96), "black")
for i in range(7):
    y = 2.95 + i * 0.55
    add_box(f"Speaker grille {i+1}", (-2.55, y, -3.62), (2.55, y + 0.18, -3.34), "metal")

# Small military keypad and navigation controls.
add_box("Keypad mounting plate", (-3.1, 0.05, -3.35), (3.1, 2.25, -2.75), "black")
for row in range(2):
    for col in range(3):
        x = -2.65 + col * 2.05
        y = 0.25 + row * 0.9
        add_box(f"Keypad {row*3+col+1}", (x, y, -3.58), (x + 1.18, y + 0.55, -3.35), "button")
add_box("Emergency key", (2.55, 11.55, -2.9), (3.25, 12.25, -2.45), "red")

# Top controls, fully reversed from the first draft: volume, channel, antenna.
add_box("Volume knob", (-3.25, 12.7, -0.85), (-1.65, 14.35, 0.75), "rubber")
add_box("Channel knob", (-0.9, 12.8, -1.0), (0.9, 14.65, 0.8), "rubber")
add_box("Antenna socket", (1.85, 12.7, -1.45), (3.75, 14.55, 0.45), "rubber")
# Keep the antenna perfectly straight. Minecraft item models only support a
# small set of rotation angles; approximating the old -6 degree lean with
# many short boxes produced a conspicuous stair-step silhouette in hand.
add_box("Antenna lower", (2.2, 14.25, -1.1), (3.4, 22.15, 0.1), "black")
add_box("Antenna upper", (2.4, 22.15, -0.9), (3.2, 30.9, -0.1), "rubber")

# PTT and protected side keys.
add_box("Orange push-to-talk key", (-5.05, 6.5, -1.45), (-4.45, 10.0, 1.25), "orange")
add_box("Side function key 1", (-5.0, 4.75, -1.05), (-4.42, 5.85, 0.85), "button")
add_box("Side function key 2", (-5.0, 3.15, -1.05), (-4.42, 4.25, 0.85), "button")

# Rear mounting hardware: hook above the vertical spine as requested.
add_box("Rear belt clip spine", (-1.45, 2.35, 2.45), (1.45, 9.25, 3.15), "black")
add_box("Rear belt clip hook", (-1.8, 8.9, 2.55), (1.8, 10.25, 3.65), "metal")

group_id = str(uuid.uuid4())
bbmodel = {
    "meta": {"format_version": "5.0", "model_format": "free", "box_uv": False},
    "name": "Military-Intercom-Handheld-Radio",
    "model_identifier": "military_intercom",
    "visible_box": [1, 1, 0],
    "variable_placeholders": "",
    "resolution": {"width": ATLAS, "height": ATLAS},
    "elements": elements,
    "groups": [{
        "name": "Military handheld radio",
        "uuid": group_id,
        "export": True,
        "locked": False,
        "origin": [0, 0, 0],
        "rotation": [0, 0, 0],
        "children": [],
        "visibility": True,
        "isOpen": True,
    }],
    "outliner": [{"uuid": group_id, "isOpen": True, "children": children}],
    "textures": [{
        "name": "Military-Intercom-Texture.png",
        "relative_path": "Military-Intercom-Texture.png",
        "folder": "",
        "namespace": "deathwithwings",
        "id": "0",
        "group": "",
        "scope": 0,
        "width": ATLAS,
        "height": ATLAS,
        "uv_width": ATLAS,
        "uv_height": ATLAS,
        "particle": False,
        "use_as_default": True,
        "layers_enabled": False,
        "sync_to_project": "",
        "file_format": "png",
        "render_mode": "default",
        "render_sides": "auto",
        "wrap_mode": "repeat",
        "pbr_channel": "color",
        "fps": 7,
        "frame_time": 1,
        "frame_order_type": "loop",
        "frame_order": "",
        "frame_interpolate": False,
        "visible": True,
        "internal": True,
        "saved": True,
        "uuid": str(uuid.uuid4()),
        "source": texture_source,
    }],
}
(OUT / "Military-Intercom-Handheld-Radio.bbmodel").write_text(
    json.dumps(bbmodel, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

# Clean isometric concept preview generated from the same box list.
W, H, S = 1000, 1000, 24
preview = Image.new("RGBA", (W, H), (17, 20, 19, 255))
draw = ImageDraw.Draw(preview)

def project(point):
    x, y, z = point
    return (W/2 + S*(0.82*x - 0.82*z), H*0.82 - S*(0.34*x + y + 0.34*z))

def shade(c, factor):
    return tuple(max(0, min(255, int(v*factor))) for v in c[:3]) + (255,)

def draw_box(e):
    x0,y0,z0=e["from"]; x1,y1,z1=e["to"]
    material = next(name for name,uv in swatches.items() if uv == e["faces"]["north"]["uv"])
    c=palette[material]
    top=[project((x0,y1,z0)),project((x1,y1,z0)),project((x1,y1,z1)),project((x0,y1,z1))]
    front=[project((x0,y0,z0)),project((x1,y0,z0)),project((x1,y1,z0)),project((x0,y1,z0))]
    side=[project((x1,y0,z0)),project((x1,y0,z1)),project((x1,y1,z1)),project((x1,y1,z0))]
    draw.polygon(front,fill=shade(c,0.82),outline=(8,10,9,255),width=2)
    draw.polygon(side,fill=shade(c,0.63),outline=(8,10,9,255),width=2)
    draw.polygon(top,fill=shade(c,1.13),outline=(8,10,9,255),width=2)

# Draw rear/deep boxes first and the front-mounted controls last.
for e in sorted(elements, key=lambda e: (e["from"][2], -e["from"][1]), reverse=True):
    draw_box(e)
draw.text((36, 36), "MILITARY HANDHELD RADIO  |  BLOCKBENCH MODEL PREVIEW", fill=(178,193,168,255))
preview.save(OUT / "Military-Intercom-Handheld-Radio-Preview.png")

print(OUT / "Military-Intercom-Handheld-Radio.bbmodel")
print(OUT / "Military-Intercom-Handheld-Radio-Preview.png")
