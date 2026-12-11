"""Validate the update repository before release."""
import base64
import hashlib
import hmac
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PLAYER = ROOT / "player"
OBJECTS = ROOT / "objects"

BOOTSTRAP_COPIES = ("Launcher.class", "Play.cmd", "Update-Client.ps1", "updates.url")

MANIFEST_MODULUS = (
    "kwpQkB2D7m2bMUYJK1n5RVjdniMlcRAcRsy7nZcaGjb7sxSNOgCcuEGpadX8+IUz6I1CQt+"
    "BeSkNZSc1gnVMD/T60Nl0s2Yc7UiKJTqLTFYfMVLiJY7RdYFh9NnUIqp4rtsfbEEYyO/cjfIgf"
    "MzOAqx8TN6ZTR1wiHMehQZHgA7+gZXr/adGLbWt18ndFgeFCDvt8gJw7HRbFgMypw7nv9NMhdXe/"
    "ioPzN56XPNW/hVuu+xvP4qGkaYMsRYeBWpzdLNJcCb9hQRHEHZeDDvYjKP1AhqQ2AxVcTecryp+G"
    "KhkOK7Qoif7ywe9T7/4ngYH55crtPd/cPXC43WJfMw2zw=="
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

    version = manifest["version"].strip() + "\n"
    if assembled:
        for name in ("player/build-version.txt", "server/build-version.txt"):
            path = ROOT / name
            if not path.is_file() or path.read_text("utf-8") != version:
                errors += fail(f"build version missing or stale: {name}")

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
