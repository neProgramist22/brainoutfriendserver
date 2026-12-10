"""Build the client update repository from a tested BrainOut installation."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = re.compile(r"[a-z0-9][a-z0-9_-]*\.zip")

def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def build(game):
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
    print(f"{release}: {len(files)} managed files")
if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("game", type=Path)
    from assemble import assemble
    game = parser.parse_args().game.resolve()
    build(game)
    assemble(game)
