import base64
import json
import math
from pathlib import Path


PROJECT = Path(__file__).resolve().parents[1]
WORKSPACE = Path(__file__).resolve().parents[2]
SOURCE_MODEL = WORKSPACE / "outputs" / "Military-Intercom-Handheld-Radio.bbmodel"
MODEL_TARGET = PROJECT / "src/main/resources/assets/deathwithwings/models/item/intercom.json"
TEXTURE_TARGET = PROJECT / "src/main/resources/assets/deathwithwings/textures/item/intercom_3d.png"

# Fit the Blockbench model inside Minecraft's accepted element coordinate range
# while preserving the proportions and the existing item display transforms.
GEOMETRY_SCALE = 0.9
GEOMETRY_OFFSET = (8.0, 2.2, 8.0)


def transform_point(point):
    return [
        round(point[0] * GEOMETRY_SCALE + GEOMETRY_OFFSET[0], 5),
        round(point[1] * GEOMETRY_SCALE + GEOMETRY_OFFSET[1], 5),
        round(point[2] * GEOMETRY_SCALE + GEOMETRY_OFFSET[2], 5),
    ]


def rotate_z(point, origin, degrees):
    radians = math.radians(degrees)
    cosine = math.cos(radians)
    sine = math.sin(radians)
    dx = point[0] - origin[0]
    dy = point[1] - origin[1]
    return [
        origin[0] + cosine * dx - sine * dy,
        origin[1] + sine * dx + cosine * dy,
        point[2],
    ]


def minecraft_faces(source_faces):
    converted = {}
    for direction, face in source_faces.items():
        uv = face.get("uv", [0, 0, 32, 32])
        # Minecraft model UV space is always 0..16, independent of PNG size.
        converted[direction] = {
            "uv": [round(value * 16.0 / 128.0, 5) for value in uv],
            "texture": "#atlas",
        }
    return converted


def plain_element(element):
    return {
        "name": element["name"],
        "from": transform_point(element["from"]),
        "to": transform_point(element["to"]),
        "faces": minecraft_faces(element["faces"]),
    }


def baked_rotation_elements(element):
    """Approximate the unsupported six-degree antenna tilt with short boxes."""
    rotation = element["rotation"]
    if rotation.get("axis") != "z":
        raise ValueError(f"Unsupported baked rotation axis: {rotation.get('axis')}")

    start = element["from"]
    end = element["to"]
    height = end[1] - start[1]
    segments = max(4, math.ceil(height / 1.15))
    result = []

    for index in range(segments):
        y0 = start[1] + height * index / segments
        y1 = start[1] + height * (index + 1) / segments
        corners = []
        for x in (start[0], end[0]):
            for y in (y0, y1):
                for z in (start[2], end[2]):
                    corners.append(rotate_z([x, y, z], rotation["origin"], rotation["angle"]))

        local_from = [min(point[axis] for point in corners) for axis in range(3)]
        local_to = [max(point[axis] for point in corners) for axis in range(3)]
        result.append({
            "name": f'{element["name"]} segment {index + 1}',
            "from": transform_point(local_from),
            "to": transform_point(local_to),
            "faces": minecraft_faces(element["faces"]),
        })
    return result


def main():
    source = json.loads(SOURCE_MODEL.read_text(encoding="utf-8"))
    elements = []
    for element in source["elements"]:
        if "rotation" in element:
            elements.extend(baked_rotation_elements(element))
        else:
            elements.append(plain_element(element))

    model = {
        "credit": "Rugged military handheld radio - Blockbench source integrated by Codex",
        "ambientocclusion": True,
        "gui_light": "front",
        "textures": {
            "atlas": "deathwithwings:item/intercom_3d",
            "particle": "deathwithwings:item/intercom_3d",
        },
        "display": {
            "gui": {"rotation": [28, 220, 0], "translation": [0, -3.2, 0], "scale": [0.54, 0.54, 0.54]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.28, 0.28, 0.28]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.48, 0.48, 0.48]},
            "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 3, 1], "scale": [0.33, 0.33, 0.33]},
            "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 3, 1], "scale": [0.33, 0.33, 0.33]},
            "firstperson_righthand": {"rotation": [0, 90, 0], "translation": [1.13, 3.2, 1.13], "scale": [0.4125, 0.4125, 0.4125]},
            "firstperson_lefthand": {"rotation": [0, -90, 0], "translation": [1.13, 3.2, 1.13], "scale": [0.4125, 0.4125, 0.4125]},
        },
        "elements": elements,
    }

    texture_source = source["textures"][0]["source"]
    prefix = "data:image/png;base64,"
    if not texture_source.startswith(prefix):
        raise ValueError("The approved Blockbench model does not contain an embedded PNG texture")

    MODEL_TARGET.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    TEXTURE_TARGET.write_bytes(base64.b64decode(texture_source[len(prefix):]))
    print(f"Wrote {len(elements)} Minecraft model elements")
    print(MODEL_TARGET)
    print(TEXTURE_TARGET)


if __name__ == "__main__":
    main()
