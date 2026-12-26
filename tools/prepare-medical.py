"""Rebuild the client or server base package with medical items and UI texts."""
import json
from pathlib import Path
import sys
import zipfile


def build(src, dst):
    if src.resolve() == dst.resolve():
        raise ValueError("Choose a separate output archive")
    with zipfile.ZipFile(src) as source, zipfile.ZipFile(dst, "w") as out:
        db = json.loads(source.read("content.json"))
        items = db["content"]
        bandage = items["consumable-item-bandages"]
        bandage.update({"class": "content.consumable.DecayConsumableContent", "uses": 2, "stacks": False})
        paper = items["consumable-item-toilet-paper"]
        paper["description"] = "ITEM_TOILET_PAPER_DESC"
        for comp in bandage["components"]:
            if comp.get("class","").endswith(("ClientItemActivatorComponent", "ServerBleedingItemActivatorComponent")) and comp not in paper["components"]:
                paper["components"].append(comp)
        texts = json.loads(source.read("data/texts.json"))
        for key, value in {
            "ITEM_EXTENDED_STORAGE_CRATE_DESC": "Занимает руки и снижает скорость на 25%. Можно продать на компьютере.",
            "FRIENDS_DISARM": "Обезвреживание клеймора",
            "ITEM_BANDAGE_DESC": "Останавливает кровотечение. Два применения.",
            "ITEM_TOILET_PAPER_DESC": "Можно использовать вместо бинта, чтобы остановить кровотечение.",
            "FRIENDS_WINTER_JACKET_DESC": "Согревает и защищает от холода. Можно носить вместе с бронежилетом.",
        }.items():
            texts["data"].setdefault(key, {})["RU"] = value
        modified = {"content.json": db, "data/texts.json": texts}
        for entry in source.infolist():
            raw = (json.dumps(modified[entry.filename], ensure_ascii=False, separators=(",", ":")).encode()
                   if entry.filename in modified else source.read(entry))
            out.writestr(entry, raw)


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
