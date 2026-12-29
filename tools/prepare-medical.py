"""Rebuild the client or server base package with medical items and UI texts."""
import json
from pathlib import Path
import sys
import subprocess
import shutil
import tempfile
import zipfile


def build(src, dst):
    if src.resolve() == dst.resolve():
        raise ValueError("Choose a separate output archive")
    with zipfile.ZipFile(src) as source, zipfile.ZipFile(dst, "w") as out:
        db = json.loads(source.read("content.json"))
        items = db["content"]
        for component in items.get("death-drop-item", {}).get("components", []):
            if "timeToLive" in component:
                component["timeToLive"] = 300
        page = "content/textures/ICONS.png"
        lamp = None
        if page in source.namelist():
            atlas = source.read("content/textures/ICONS.atlas").replace(b"\r", b"")
            for key, pos in [(b"icon-item-flashlight", b"670, 120"), (b"icon-item-flashlight-small", b"731, 60")]:
                if key + b"\n  rotate: false\n  xy: " + pos + b"\n" not in atlas:
                    raise ValueError("Flashlight atlas layout changed")
            with tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                (root/"in.png").write_bytes(source.read(page))
                java = Path(__file__).resolve().parents[2]/"BrainOut/runtime/bin/java.exe"
                subprocess.run([java if java.exists() else "java", Path(__file__).with_name("ChestLamp.java"),
                                root/"in.png", root/"out.png", root/"lamp.png"], check=True)
                lamp = (root/"out.png").read_bytes()
        shield = items.get("instrument-shield")
        if shield and not any(c["class"].endswith(".IconComponent") for c in shield["components"] if "class" in c):
            shield["components"].append({"class":"content.components.IconComponent", "tag":"client",
                                         "big-icon":"icon-instrument-shield-vant"})
        bandage = items["consumable-item-bandages"]
        bandage.update({"class": "content.consumable.DecayConsumableContent", "uses": 2, "stacks": False})
        paper = items["consumable-item-toilet-paper"]
        paper["description"] = "ITEM_TOILET_PAPER_DESC"
        for comp in bandage["components"]:
            if comp.get("class","").endswith(("ClientItemActivatorComponent", "ServerBleedingItemActivatorComponent")) and comp not in paper["components"]:
                paper["components"].append(comp)
        texts = json.loads(source.read("data/texts.json"))
        for key, value in {
            "ITEM_FLASHLIGHT": "Нагрудный фонарь",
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
            out.writestr(entry, lamp if lamp and entry.filename == page else raw)


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
