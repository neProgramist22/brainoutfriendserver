"""Assemble release archives from the update repository and the server folder."""
import argparse
import hashlib
import json
import shutil
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

BOOTSTRAP_NAMES = (
    "Launcher.class",
    "Play.cmd",
    "Update-Client.ps1",
    "updates.url",
)

SERVER_IGNORE = {
    "runtime",
    "accounts",
    "backups",
    "Invitations",
    ".brainout-update",
    "build-version.txt",
    "console-command.txt",
    "Thumbs.db",
    ".DS_Store",
}
SERVER_IGNORE_SUFFIXES = (".log", ".tmp", ".bak")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def copy(src, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)


def reset(path):
    if path.exists():
        shutil.rmtree(path)
    path.mkdir(parents=True)


def ignore_local(folder, names):
    ignored = set()

    for name in names:
        path = Path(folder) / name
        if name in SERVER_IGNORE or name.endswith(SERVER_IGNORE_SUFFIXES) or name == "settings.json":
            ignored.add(name)
        elif path.is_dir() and name == "__pycache__":
            ignored.add(name)

    return ignored


def make_zip(folder, archive):
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as zipped:
        for path in sorted(folder.rglob("*")):
            if path.is_file():
                zipped.write(path, (Path(folder.name) / path.relative_to(folder)).as_posix())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("runtime", nargs="?", type=Path, default=ROOT / "runtime",
                        help="minimal Java runtime built with tools/build-runtime.ps1")
    args = parser.parse_args()

    runtime = args.runtime.resolve()
    if not (runtime / "bin/java.exe").is_file():
        print("ERROR: runtime is missing; run tools/build-runtime.ps1 first", file=sys.stderr)
        return 1

    manifest = json.loads((ROOT / "manifest.json").read_text("utf-8"))
    version = manifest["version"].strip()
    objects = ROOT / "objects"
    dist = ROOT / "dist"

    reset(dist)

    player = dist / "player"
    for item in manifest["files"]:
        source = objects / (item["sha256"] + ".bin")
        if not source.is_file():
            print(f"ERROR: missing object {source.name}", file=sys.stderr)
            return 1
        if digest(source) != item["sha256"]:
            print(f"ERROR: damaged object {source.name}", file=sys.stderr)
            return 1
        copy(source, player / item["path"])

    for name in BOOTSTRAP_NAMES:
        copy(ROOT / "bootstrap" / name, player / name)

    for name in ("manifest.json", "manifest.json.sig"):
        copy(ROOT / name, player / ".brainout-update" / "installed" / name)
    shutil.copytree(runtime, player / "runtime")
    copy(ROOT / "LICENSE", player / "LICENSE")
    (player / "build-version.txt").write_text(version + "\n", "utf-8")

    source_server = ROOT / "server"
    if not (source_server / "server/brainout-server.jar").is_file():
        print("ERROR: server folder is incomplete", file=sys.stderr)
        return 1

    server = dist / "server"
    shutil.copytree(source_server, server, ignore=ignore_local)
    shutil.copytree(runtime, server / "runtime")
    server_manifest = json.loads((ROOT / "server-manifest.json").read_text("utf-8"))
    (server / "build-version.txt").write_text(server_manifest["version"] + "\n", "utf-8")

    make_zip(player, dist / "BrainOut-Player.zip")
    make_zip(server, dist / "BrainOut-Server.zip")

    sums = []
    for name in ("BrainOut-Player.zip", "BrainOut-Server.zip"):
        archive = dist / name
        sums.append(f"{digest(archive)}  {name}")

    (dist / "SHA256SUMS.txt").write_text("\n".join(sums) + "\n", "utf-8")

    print(f"Version: {version}")
    for name in ("BrainOut-Player.zip", "BrainOut-Server.zip"):
        print(f"{name}: {(dist / name).stat().st_size / 1024 / 1024:.1f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
