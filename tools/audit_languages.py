import json
import pathlib
import re


ROOT = pathlib.Path(__file__).resolve().parents[1]
LANGUAGES = {}

for namespace in ("deathwithwings", "isometricatlas"):
    directory = ROOT / "src/main/resources/assets" / namespace / "lang"
    english = json.loads((directory / "en_us.json").read_text(encoding="utf-8"))
    chinese = json.loads((directory / "zh_cn.json").read_text(encoding="utf-8"))
    LANGUAGES[namespace] = (english, chinese)
    print(
        namespace,
        "en", len(english),
        "zh", len(chinese),
        "missing_en", sorted(set(chinese) - set(english)),
        "missing_zh", sorted(set(english) - set(chinese)),
    )

source = "\n".join(
    path.read_text(encoding="utf-8")
    for path in (ROOT / "src/main/java").rglob("*.java")
)
keys = set(re.findall(
    r'"((?:screen|message|hud|options|key|item|entity|subtitles|death|'
    r'gamerule|itemGroup)\.[A-Za-z0-9_.-]+)"',
    source,
))
for namespace, (english, _) in LANGUAGES.items():
    expected = {
        key for key in keys
        if f".{namespace}." in key or key.startswith(f"itemGroup.{namespace}")
    }
    print(
        namespace,
        "missing_language_keys",
        sorted(expected - set(english)),
    )

print("hardcoded_chinese", len(re.findall(r"[\u4e00-\u9fff]", source)))
print(
    "old_names",
    [name for name in ("Isometric Atlas", "Isometric World Map", "Rocket Strike")
     if name in source],
)
