"""Validate the update repository before release."""
import base64
import hashlib
import hmac
import importlib.util
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PLAYER = ROOT / "player"
OBJECTS = ROOT / "objects"

BOOTSTRAP_COPIES = ("Launcher.class", "Play.cmd", "Update-Client.ps1", "updates.url")

MANIFEST_MODULUS = (
    "tWTVpIg16x8nv/DQG3F0GIAU4HDBqK933qCg7+VirXCgbt0AiqQp5riHLknWAoYDteidkCBcFcWO"
    "9NP3D0nwDMawWUjrjlmdnSLxREuyTJ0ut9XwqYtHt3MDhyxYxFRMEiOrb9kuoDLl2LyeP6UHWFMQ"
    "mQsLIzMY/m8HlHiho6af8F1Ws6lNutcPKZBayFs4trzJ0Ah8BbKcWO2SKbo0hZLumph3PmYC6bgx"
    "R1QnB5XiImuos4UZngTkpuEuIb1dPHQ/zk5OgymwDJ402LaLY1amknSQVxO4i++FUDFqu0pOhn5d"
    "o/khjTYr9xRBQwXf/EWbdM6aljLXplSedMgA/Q=="
)
MANIFEST_EXPONENT = "AQAB"


def verify_manifest_signature(manifest_bytes, signature):
    modulus = int.from_bytes(base64.b64decode(MANIFEST_MODULUS), "big")
    exponent = int.from_bytes(base64.b64decode(MANIFEST_EXPONENT), "big")
    signature = int.from_bytes(base64.b64decode(signature), "big")
    size = (modulus.bit_length() + 7) // 8

    if signature >= modulus:
        return False

    decoded = pow(signature, exponent, modulus).to_bytes(size, "big")
    digest = hashlib.sha256(manifest_bytes).digest()
    prefix = bytes.fromhex("3031300d060960864801650304020105000420")
    expected = (b"\x00\x01" + b"\xff" * (size - len(prefix) - len(digest) - 3)
                + b"\x00" + prefix + digest)

    return hmac.compare_digest(decoded, expected)



def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fail(message):
    print("ERROR: " + message)
    return 1


def load_server_rules():
    spec = importlib.util.spec_from_file_location("build_server", ROOT / "tools" / "build-server.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def check_server():
    server = ROOT / "server"
    manifest_path = ROOT / "server-manifest.json"
    signature_path = ROOT / "server-manifest.json.sig"
    if not manifest_path.is_file() or not signature_path.is_file():
        return fail("server-manifest.json or its signature is missing")

    manifest_bytes = manifest_path.read_bytes()
    try:
        valid = verify_manifest_signature(manifest_bytes, signature_path.read_text("ascii").strip())
    except Exception:
        valid = False
    if not valid:
        return fail("server manifest signature is invalid")

    manifest = json.loads(manifest_bytes.decode("utf-8"))
    if manifest.get("format") != 1:
        return fail("unsupported server manifest format")

    payload = dict(format=1, files=manifest.get("files", []), removed=manifest.get("removed", []))
    release = hashlib.sha256(json.dumps(payload, sort_keys=True).encode()).hexdigest()[:16]
    if manifest.get("version") != release:
        return fail("server manifest version does not match its contents")

    rules = load_server_rules()
    errors = 0
    listed = set()
    for item in manifest["files"]:
        path = server / item["path"]
        listed.add(item["path"])
        if not path.is_file():
            errors += fail(f"server file is missing: {item['path']}")
        elif path.stat().st_size != item["size"] or digest(path) != item["sha256"]:
            errors += fail(f"server file differs from the manifest: {item['path']}")

    for path in server.rglob("*"):
        if not path.is_file():
            continue
        relative = path.relative_to(server)
        if rules.is_managed(relative) and relative.as_posix() not in listed:
            errors += fail(f"unmanaged file in server/: {relative.as_posix()}")

    for name in ("Update-Server.ps1", "Start-Server.cmd"):
        if not (server / name).is_file():
            errors += fail(f"missing server file: {name}")

    return errors


def main():
    manifest_path = ROOT / "manifest.json"
    if not manifest_path.is_file():
        return fail("manifest.json is missing")

    if not (ROOT / "manifest.json.sig").is_file():
        return fail("manifest.json.sig is missing")

    manifest_bytes = manifest_path.read_bytes()
    signature = (ROOT / "manifest.json.sig").read_text("ascii").strip()

    try:
        signature_valid = verify_manifest_signature(manifest_bytes, signature)
    except Exception:
        signature_valid = False

    if not signature_valid:
        return fail("manifest signature is invalid (was the manifest changed without re-signing?)")

    manifest = json.loads(manifest_bytes.decode("utf-8"))
    if manifest.get("format") != 1:
        return fail("unsupported manifest format")
    if len(manifest.get("version", "")) != 16:
        return fail("manifest version must be 16 hex characters")

    referenced = set()
    errors = 0
    assembled = PLAYER.is_dir()

    for item in manifest.get("files", []):
        obj = OBJECTS / (item["sha256"] + ".bin")

        if not obj.is_file():
            errors += fail(f"missing object: {item['sha256']}")
        elif digest(obj) != item["sha256"]:
            errors += fail(f"damaged object: {item['sha256']}")
        referenced.add(item["sha256"])

        if not assembled:
            continue

        path = PLAYER / item["path"]
        if not path.is_file():
            errors += fail(f"missing player file: {item['path']}")
            continue
        if path.stat().st_size != item["size"]:
            errors += fail(f"size mismatch: {item['path']}")
        if digest(path) != item["sha256"]:
            errors += fail(f"hash mismatch: {item['path']}")

    for extra in OBJECTS.glob("*.bin"):
        if extra.stem not in referenced:
            errors += fail(f"unreferenced object: {extra.name}")

    for name in BOOTSTRAP_COPIES:
        source = ROOT / "bootstrap" / name
        if not source.is_file():
            errors += fail(f"missing bootstrap file: {name}")
            continue
        if not assembled:
            continue
        copy = PLAYER / name
        if not copy.is_file() or digest(source) != digest(copy):
            errors += fail(f"bootstrap copy differs: {name}")

    if assembled:
        server_version = json.loads((ROOT / "server-manifest.json").read_text("utf-8"))["version"]
        expected = {"player/build-version.txt": manifest["version"], "server/build-version.txt": server_version}
        for name, value in expected.items():
            path = ROOT / name
            if not path.is_file() or path.read_text("utf-8") != value + "\n":
                errors += fail(f"build version missing or stale: {name}")

    import bootfiles
    bootfiles.validate(verify_manifest_signature)
    errors += check_server()

    if errors:
        print(f"{errors} error(s)")
        return 1

    if assembled:
        print("Repository OK: manifest, objects, bootstrap and build version match")
    else:
        print("Repository OK: manifest, signature and objects match "
              "(player is not assembled, copy checks skipped)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
