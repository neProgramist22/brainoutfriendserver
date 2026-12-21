"""Build the signed update manifest for the server folder (server/)."""
import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

if sys.version_info < (3, 11):
    raise SystemExit("Python 3.11 or newer is required (hashlib.file_digest)")

ROOT = Path(__file__).resolve().parents[1]
SERVER = ROOT / "server"

EXCLUDED_DIRS = {"runtime", "accounts", "backups", "Invitations", "__pycache__", ".brainout-update"}
EXCLUDED_NAMES = {"Start-Server.cmd", "Update-Server.ps1", "updates.url", "build-version.txt", "settings.json",
                  "console-command.txt", "Thumbs.db", ".DS_Store"}
EXCLUDED_SUFFIXES = {".log", ".tmp", ".bak"}


def is_managed(relative):
    if any(part in EXCLUDED_DIRS for part in relative.parts[:-1]):
        return False
    return relative.name not in EXCLUDED_NAMES and relative.suffix not in EXCLUDED_SUFFIXES


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def managed_files():
    for path in sorted(SERVER.rglob("*")):
        if path.is_file() and is_managed(path.relative_to(SERVER)):
            yield path.relative_to(SERVER).as_posix(), path


def fingerprint(files):
    records = {f["path"]: f["sha256"] for f in files if f["path"] == "client/brainout-desktop.jar"
               or (f["path"].startswith("client/packages/") and f["path"].endswith(".zip"))}
    if "client/brainout-desktop.jar" not in records or len(records) < 6:
        raise ValueError("Incomplete client manifest")
    data = "".join(f"{path}={records[path]}\n" for path in sorted(records))
    return hashlib.sha256(data.encode("utf-8")).hexdigest()


def build(sign_key, signer_dir, java):
    client = json.loads((ROOT / "manifest.json").read_text("utf-8"))
    (SERVER / "server/client.sha256").write_text(fingerprint(client["files"]), "ascii")
    manifest_path = ROOT / "server-manifest.json"
    previous = json.loads(manifest_path.read_text("utf-8")) if manifest_path.exists() else {}

    files = []
    for name, path in managed_files():
        files.append(dict(path=name, sha256=digest(path), size=path.stat().st_size))

    current = {f["path"] for f in files}
    old = set(previous.get("removed", [])) | {f["path"] for f in previous.get("files", [])}
    removed = sorted(old - current)

    payload = dict(format=1, files=files, removed=removed)
    release = hashlib.sha256(json.dumps(payload, sort_keys=True).encode()).hexdigest()[:16]
    manifest_path.write_text(json.dumps(dict(**payload, version=release), indent=2) + "\n", "utf-8", newline="\n")
    print(f"{release}: {len(files)} server file(s), {len(removed)} removed")

    if sign_key:
        signature = ROOT / "server-manifest.json.sig"
        subprocess.run([java, "-cp", str(signer_dir), "ManifestSigner", "sign",
                        str(manifest_path), str(sign_key), str(signature)], check=True)
        print(f"Signed: {signature.name}")
    else:
        print("Not signed: pass --sign-key, --signer-dir and --java to sign the manifest")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--sign-key", type=Path, help="private key file used by ManifestSigner")
    parser.add_argument("--signer-dir", type=Path, help="directory with compiled ManifestSigner.class")
    parser.add_argument("--java", default="java", help="java executable for signing")
    args = parser.parse_args()
    build(args.sign_key, args.signer_dir, args.java)
