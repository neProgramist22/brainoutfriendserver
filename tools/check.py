"""Validate the update repository before release."""
import hashlib
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PLAYER = ROOT / "player"
OBJECTS = ROOT / "objects"

BOOTSTRAP_COPIES = ("Launcher.class", "Play.cmd", "Update-Client.ps1", "updates.url")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fail(message):
    print("ERROR: " + message)
    return 1


def main():
    manifest_path = ROOT / "manifest.json"
    if not manifest_path.is_file():
        return fail("manifest.json is missing")

    if not (ROOT / "manifest.json.sig").is_file():
        return fail("manifest.json.sig is missing")

    manifest = json.loads(manifest_path.read_text("utf-8"))
    if manifest.get("format") != 1:
        return fail("unsupported manifest format")
    if len(manifest.get("version", "")) != 16:
        return fail("manifest version must be 16 hex characters")

    referenced = set()
    errors = 0

    for item in manifest.get("files", []):
        path = PLAYER / item["path"]
        obj = OBJECTS / (item["sha256"] + ".bin")

        if not path.is_file():
            errors += fail(f"missing player file: {item['path']}")
            continue
        if path.stat().st_size != item["size"]:
            errors += fail(f"size mismatch: {item['path']}")
        if digest(path) != item["sha256"]:
            errors += fail(f"hash mismatch: {item['path']}")
        if not obj.is_file():
            errors += fail(f"missing object: {item['sha256']}")
        elif digest(obj) != item["sha256"]:
            errors += fail(f"damaged object: {item['sha256']}")
        referenced.add(item["sha256"])

    for extra in OBJECTS.glob("*.bin"):
        if extra.stem not in referenced:
            errors += fail(f"unreferenced object: {extra.name}")

    for name in BOOTSTRAP_COPIES:
        source = ROOT / "bootstrap" / name
        copy = PLAYER / name
        if not source.is_file() or not copy.is_file() or digest(source) != digest(copy):
            errors += fail(f"bootstrap copy differs: {name}")

    version = manifest["version"].strip() + "\n"
    for name in ("player/build-version.txt", "server/build-version.txt"):
        path = ROOT / name
        if not path.is_file() or path.read_text("utf-8") != version:
            errors += fail(f"build version missing or stale: {name}")

    if errors:
        print(f"{errors} error(s)")
        return 1

    print("Repository OK: manifest, objects, bootstrap and build version match")
    return 0


if __name__ == "__main__":
    sys.exit(main())
