import json
import math
import struct
import uuid
import zlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
MODEL = ROOT / "src/main/resources/assets/deathwithwings/models/entity/mlrs_rocket.bbmodel"
TEXTURE = ROOT / "src/main/resources/assets/deathwithwings/textures/entity/mlrs_rocket.png"
SIDES = 12


def face(vertices, coordinates):
    return {
        "uv": {name: list(uv) for name, uv in zip(vertices, coordinates)},
        "texture": 0,
        "vertices": vertices,
    }


def ring_mesh(name, rings, uv_region):
    vertices = {}
    faces = {}
    u0, v0, u1, v1 = uv_region
    for ring_index, (z, radius) in enumerate(rings):
        for side in range(SIDES):
            angle = side * math.tau / SIDES
            vertices[f"r{ring_index}v{side}"] = [
                round(math.cos(angle) * radius, 5),
                round(math.sin(angle) * radius, 5),
                z,
            ]
    for ring_index in range(len(rings) - 1):
        for side in range(SIDES):
            nxt = (side + 1) % SIDES
            names = [
                f"r{ring_index}v{side}",
                f"r{ring_index}v{nxt}",
                f"r{ring_index + 1}v{nxt}",
                f"r{ring_index + 1}v{side}",
            ]
            left = u0 + (u1 - u0) * side / SIDES
            right = u0 + (u1 - u0) * (side + 1) / SIDES
            top = v0 + (v1 - v0) * ring_index / max(1, len(rings) - 1)
            bottom = v0 + (v1 - v0) * (ring_index + 1) / max(1, len(rings) - 1)
            faces[str(uuid.uuid4())] = face(
                names,
                [(left, top), (right, top), (right, bottom), (left, bottom)],
            )
    front = [f"r0v{side}" for side in reversed(range(SIDES))]
    back = [f"r{len(rings) - 1}v{side}" for side in range(SIDES)]
    cap_uv = [(u0 + 1, v0 + 1)] * SIDES
    faces[str(uuid.uuid4())] = face(front, cap_uv)
    faces[str(uuid.uuid4())] = face(back, cap_uv)
    return {
        "name": name,
        "type": "mesh",
        "uuid": str(uuid.uuid4()),
        "origin": [0, 0, 0],
        "rotation": [0, 0, 0],
        "shading": "smooth",
        "vertices": vertices,
        "faces": faces,
    }


def fin_mesh(index, angle):
    radial = (math.cos(angle), math.sin(angle))
    tangent = (-math.sin(angle), math.cos(angle))
    outline = [
        (1.35, 5.2),
        (1.25, 11.8),
        (3.65, 10.8),
        (2.05, 6.9),
    ]
    thickness = 0.17
    vertices = {}
    for layer, sign in enumerate((-1.0, 1.0)):
        for point, (radius, z) in enumerate(outline):
            vertices[f"l{layer}v{point}"] = [
                round(radial[0] * radius + tangent[0] * thickness * sign, 5),
                round(radial[1] * radius + tangent[1] * thickness * sign, 5),
                z,
            ]
    faces = {}
    front = [f"l0v{i}" for i in range(4)]
    back = [f"l1v{i}" for i in reversed(range(4))]
    gold_uv = [(1, 18), (14, 18), (14, 30), (1, 30)]
    faces[str(uuid.uuid4())] = face(front, gold_uv)
    faces[str(uuid.uuid4())] = face(back, gold_uv)
    for point in range(4):
        nxt = (point + 1) % 4
        names = [f"l0v{point}", f"l0v{nxt}", f"l1v{nxt}", f"l1v{point}"]
        faces[str(uuid.uuid4())] = face(
            names,
            [(1, 18), (14, 18), (14, 22), (1, 22)],
        )
    return {
        "name": f"tail_fin_{index + 1}",
        "type": "mesh",
        "uuid": str(uuid.uuid4()),
        "origin": [0, 0, 0],
        "rotation": [0, 0, 0],
        "shading": "flat",
        "vertices": vertices,
        "faces": faces,
    }


elements = [
    ring_mesh(
        "light_gray_nose_cone",
        [(-16.4, 0.12), (-15.7, 0.48), (-14.3, 1.12), (-12.7, 1.52)],
        (17, 1, 31, 15),
    ),
    ring_mesh(
        "dark_gray_warhead_section",
        [(-12.7, 1.52), (-11.8, 1.58), (-7.2, 1.58)],
        (17, 17, 31, 31),
    ),
    ring_mesh(
        "golden_motor_body",
        [(-7.2, 1.58), (-6.5, 1.6), (8.8, 1.6), (10.6, 1.42), (11.4, 1.18)],
        (1, 1, 15, 15),
    ),
    ring_mesh(
        "rear_nozzle",
        [(11.35, 1.18), (12.4, 1.08), (13.0, 0.82)],
        (17, 17, 31, 31),
    ),
]
elements.extend(fin_mesh(index, index * math.pi / 2.0) for index in range(4))

document = {
    "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
    "name": "MLRS Rocket Smooth",
    "model_identifier": "deathwithwings:mlrs_rocket",
    "resolution": {"width": 32, "height": 32},
    "elements": elements,
    "groups": [],
    "outliner": [element["uuid"] for element in elements],
    "textures": [
        {
            "name": "mlrs_rocket.png",
            "relative_path": "../../textures/entity/mlrs_rocket.png",
            "namespace": "deathwithwings",
            "id": "0",
            "width": 32,
            "height": 32,
            "uv_width": 32,
            "uv_height": 32,
            "particle": False,
            "render_mode": "default",
            "render_sides": "auto",
            "wrap_mode": "limited",
            "visible": True,
            "internal": False,
            "saved": True,
            "uuid": str(uuid.uuid4()),
        }
    ],
}


def png_chunk(kind, data):
    return (
        struct.pack(">I", len(data))
        + kind
        + data
        + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
    )


def color(x, y):
    if x < 16 and y < 16:
        # Bright ochre-yellow motor casing with a subtle axial highlight.
        highlight = max(0, 20 - abs(x - 6) * 4)
        shade = max(0, y - 10) * 2
        return (
            min(255, 222 + highlight - shade),
            min(255, 160 + highlight - shade),
            max(10, 20 + highlight // 3),
            255,
        )
    if x >= 16 and y < 16:
        # The reference has a clearly visible pale metallic nose cone.
        light = max(0, 24 - abs(x - 22) * 4)
        return (
            min(255, 176 + light),
            min(255, 182 + light),
            min(255, 184 + light),
            255,
        )
    if x < 16:
        # Tail fins are slightly brighter than the body.
        highlight = max(0, 18 - abs(x - 7) * 3)
        return (min(255, 235 + highlight), min(255, 175 + highlight), 24, 255)
    # Dark gray section directly behind the pale cone and the rear nozzle.
    light = max(0, 12 - abs(x - 23) * 2)
    return (48 + light, 52 + light, 55 + light, 255)


MODEL.parent.mkdir(parents=True, exist_ok=True)
MODEL.write_text(json.dumps(document, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

rows = []
for y in range(32):
    row = bytearray([0])
    for x in range(32):
        row.extend(color(x, y))
    rows.append(bytes(row))
raw = b"".join(rows)
TEXTURE.parent.mkdir(parents=True, exist_ok=True)
TEXTURE.write_bytes(
    b"\x89PNG\r\n\x1a\n"
    + png_chunk(b"IHDR", struct.pack(">IIBBBBB", 32, 32, 8, 6, 0, 0, 0))
    + png_chunk(b"IDAT", zlib.compress(raw, 9))
    + png_chunk(b"IEND", b"")
)

print(MODEL)
print(TEXTURE)
