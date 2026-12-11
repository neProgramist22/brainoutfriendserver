"""Build the client update repository from a tested BrainOut installation."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import sys
import zipfile

if sys.version_info < (3, 11):
    raise SystemExit("Python 3.11 or newer is required (hashlib.file_digest)")

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = re.compile(r"[a-z0-9][a-z0-9_-]*\.zip")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def prune_objects(objects, referenced):
    removed = 0
    removed_bytes = 0

    for obj in objects.glob("*.bin"):
        if obj.stem in referenced:
            continue
        removed_bytes += obj.stat().st_size
        obj.unlink()
        removed += 1

    if removed:
        print(f"Pruned {removed} old object(s), {removed_bytes / 1024 / 1024:.1f} MB")


def build(game, prune=True):
    jar = game / "client/brainout-desktop.jar"
    packages = sorted((game / "client/packages").glob("*.zip"))

    if not jar.is_file() or not {"base.zip", "mainmenu.zip", "freeplay.zip"} <= {p.name for p in packages}:
        raise ValueError("Expected the tested client folder with its packages")

    manifest = ROOT / "manifest.json"
    previous = json.loads(manifest.read_text("utf-8")) if manifest.exists() else {}
    files = []
    objects = ROOT / "objects"
    objects.mkdir(exist_ok=True)

    for path in [jar, *packages]:
        if path != jar and not PACKAGE.fullmatch(path.name):
            raise ValueError(f"Unexpected package name: {path.name}")

        sha = digest(path)
        obj = objects / (sha + ".bin")

        if not obj.exists():
            with zipfile.ZipFile(path) as archive:
                if archive.testzip():
                    raise ValueError(f"Damaged archive: {path}")
            temp = obj.with_suffix(".tmp")
            shutil.copyfile(path, temp)
            if digest(temp) != sha:
                raise RuntimeError(f"File changed while copying: {path}")
            temp.replace(obj)
        elif digest(obj) != sha:
            raise RuntimeError(f"Damaged update object: {obj}")

        files.append(dict(path=path.relative_to(game).as_posix(), sha256=sha, size=path.stat().st_size))

    old = set(previous.get("removed", [])) | {f["path"] for f in previous.get("files", [])}
    removed = sorted(old - {f["path"] for f in files})
    payload = dict(format=1, files=files, removed=removed)
    release = hashlib.sha256(json.dumps(payload, sort_keys=True).encode()).hexdigest()[:16]

    tmp = manifest.with_suffix(".tmp")
    tmp.write_text(json.dumps(dict(**payload, version=release), indent=2) + "\n", "utf-8")
    tmp.replace(manifest)

    if prune:
        prune_objects(objects, {f["sha256"] for f in files})

    print(f"{release}: {len(files)} managed files")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("game", type=Path)
    parser.add_argument("--keep-old-objects", action="store_true",
                        help="do not delete objects that the manifest no longer references")
    from assemble import assemble

    args = parser.parse_args()
    game = args.game.resolve()
    build(game, prune=not args.keep_old_objects)
    assemble(game)
