"""Build and verify the shared, separately signed startup channel."""
import base64
import hashlib
import json
import subprocess
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CHANNEL = ROOT / "self"
TARGETS = {
    "player": ["self/Update-Boot.ps1", "bootstrap/Launcher.class", "bootstrap/Update-Client.ps1"],
    "server": ["self/Update-Boot.ps1", "server/Update-Server.ps1"],
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def pack(runtime):
    if not (runtime / "bin/javaw.exe").is_file() or "java.naming" not in (runtime / "release").read_text():
        raise ValueError("Incomplete Windows runtime")
    with zipfile.ZipFile(CHANNEL / "runtime.zip", "w", zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        for path in sorted(runtime.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(runtime).as_posix())


def describe():
    archive = CHANNEL / "runtime.zip"
    payload = {"format": 1, "runtime": sha(archive.read_bytes()), "roles": {}}
    with zipfile.ZipFile(archive) as z:
        payload["tree"] = {name: sha(z.read(name)) for name in z.namelist() if not name.endswith("/")}
        if "java.naming" not in z.read("release").decode() or "bin/javaw.exe" not in payload["tree"]:
            raise ValueError("Missing Java modules")
    for role, files in TARGETS.items():
        payload["roles"][role] = {name: sha((ROOT / name).read_bytes()) for name in files}
    return json.dumps(payload, sort_keys=True, separators=(",", ":")).encode()


def sign(key, java, classes):
    data = describe()
    temp = Path(classes) / "startup.json"
    temp.write_bytes(data)
    sig = temp.with_suffix(".sig")
    subprocess.run([java, "-cp", classes, "ManifestSigner", "sign", temp, key, sig], check=True)
    envelope = dict(payload=base64.b64encode(data).decode(), signature=sig.read_text("ascii").strip())
    (CHANNEL / "signed.json").write_text(json.dumps(envelope), "ascii")


def validate(verify):
    envelope = json.loads((CHANNEL / "signed.json").read_bytes())
    payload = base64.b64decode(envelope["payload"], validate=True)
    if not verify(payload, envelope["signature"]) or describe() != payload:
        raise ValueError("Startup manifest signature or contents do not match")
