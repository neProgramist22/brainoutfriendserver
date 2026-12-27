"""Append the trader items to either edition of base.zip. Run before signing."""
import copy
import json
import sys
import zipfile
from pathlib import Path

MEDS = [
    ("strength", "Анаболики", "Повышают грузоподъёмность на некоторое время", 180),
    ("relief", "Болеутоляющие", "Позволяют игнорировать перелом", 180),
    ("focus", "Аддералл", "Повышают концентрацию", 120),
    ("tea", "Чай", "Медленно согревает", 180),
    ("cache", "Ключ от тайника под вышкой", "Открывает тайник под вышкой", 0),
    ("note", "Неполный ключ от бункера", "Код бункера без одной цифры", 0)
]


def build(source, target):
    if source.resolve() == target.resolve():
        raise ValueError("Use a separate output archive")
    with zipfile.ZipFile(source) as src, zipfile.ZipFile(target, "w") as dst:
        content = json.loads(src.read("content.json"))
        texts = json.loads(src.read("data/texts.json"))
        for key, title, description, duration in MEDS:
            entry = copy.deepcopy(content["content"]["consumable-item-radx" if duration else "freeplay-keys-garage" if key=="cache" else "freeplay-keys-bank"])
            entry["name"] = "TRADER_" + key.upper()
            entry["description"] = entry["name"] + "_DESC"
            entry["stacks"] = bool(duration)
            for field, text in [("name", title), ("description", description)]:
                texts["data"][entry[field]] = {"RU": text, "EN": text}
            parts = []
            for part in entry["components"]:
                kind = part.get("class", "").split(".")[-1]
                if not kind or kind in ("RandomWeightComponent", "QualityComponent"):
                    continue
                if kind == "IconComponent":
                    part.update(icon="trader-"+key)
                    part["icon-small"] = part["icon"] + ("-small" if key=="cache" else "")
                if kind == "BoosterActivatorComponent":
                    part.pop("radio", None)
                    part["boosters"] = {key: {"duration": duration, "value": 1}}
                if key == "tea" and kind == "ServerBoosterActivatorComponent":
                    part.update(animation="drink-water", effect="drink-water-effect", time=5)
                if kind == "ItemComponent":
                    part.pop("consumableTags", None)
                    part["weight"] = 0.1
                parts.append(part)
            entry["components"] = parts
            content["content"]["friends-"+key] = entry
        for info in src.infolist():
            data = src.read(info)
            if info.filename in ("content.json", "data/texts.json"):
                data = json.dumps(content if info.filename == "content.json" else texts,
                                  ensure_ascii=False, separators=(",", ":")).encode()
            dst.writestr(info, data)


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
