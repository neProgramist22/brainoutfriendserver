"""Windows integration checks against actual signed components. Uses only temporary installs."""
import hashlib
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]


def digest(path):
    return hashlib.sha256(path.read_bytes()).digest()


def run(root, role, success=True):
    result = subprocess.run(["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
        "-Command", "[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false); & './Update-Boot.ps1' -Role " + role + "; exit $LASTEXITCODE"],
        cwd=root, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=100)
    output = result.stdout.decode("utf8", errors="replace")
    if (result.returncode == 0) != success:
        raise AssertionError((role, result.returncode, output))
    return output


def test(tmp, role):
    root = tmp / ("test " + role)
    root.mkdir()
    scripts = "bootstrap" if role == "player" else "server"
    updater = "Update-Client.ps1" if role == "player" else "Update-Server.ps1"
    (root / "updates.url").write_text(str(ROOT), "utf8")
    boot = root / "Update-Boot.ps1"
    old = (ROOT / "self/Update-Boot.ps1").read_bytes() + b"\r\n# previous build"
    boot.write_bytes(old)
    (root / updater).write_text("# previous updater")
    game = root / ("account.txt" if role == "player" else "server/accounts/test/profile.json")
    game.parent.mkdir(exist_ok=True, parents=True)
    game.write_bytes(b"keep")
    runtime = root / "runtime"
    runtime.mkdir()
    (runtime / "previous").write_text("v0")
    launcher = root / "Launcher.class"
    if role == "player":
        launcher.write_bytes(b"old")
    # Block the final replacement after Java and the regular updater have changed.
    with boot.open("rb"):
        out = run(root, role, False)
        print(role, "locked:", out.strip(), flush=True)
    assert (runtime / "previous").read_text() == "v0"
    assert boot.read_bytes() == old and (root / updater).read_text() == "# previous updater"
    assert role != "player" or launcher.read_bytes() == b"old"
    assert not (root / ".brainout-update/boot-pending").exists()
    print(role, run(root, role), flush=True)
    assert digest(boot) == digest(ROOT / "self/Update-Boot.ps1")
    assert digest(root / updater) == digest(ROOT / scripts / updater)
    assert role != "player" or digest(launcher) == digest(ROOT / scripts / launcher.name)
    assert "java.naming" in (runtime / "release").read_text()
    assert not run(root, role).strip()
    # A previous process exited after moving the old Java and swapping an updater.
    state = root / ".brainout-update"
    backup = state / "boot-work/old"
    backup.mkdir(parents=True)
    (state / "boot-pending").write_text("pending")
    runtime.rename(backup / "runtime")
    runtime.mkdir()
    (root / updater).rename(backup / updater)
    (root / updater).write_bytes(b"broken")
    run(root, role)
    assert digest(root / updater) == digest(ROOT / scripts / updater)
    assert (runtime / "bin/java.exe").exists() and not (state / "boot-pending").exists()
    fake = root / "bad/self"
    fake.mkdir(parents=True)
    (root / "updates.url").write_text(str(fake.parent), "utf8")
    signed = (ROOT / "self/signed.json").read_bytes()
    (fake / "signed.json").write_bytes(signed.replace(b'"signature": "', b'"signature": "AAAA'))
    run(root, role, False)
    (fake / "signed.json").write_bytes(signed)
    (fake / "runtime.zip").write_bytes(b"incomplete")
    (runtime / "release").write_text("broken")
    run(root, role, False)
    assert (runtime / "release").read_text() == "broken"
    (root / "updates.url").write_text(str(ROOT), "utf8")
    run(root, role)
    assert "java.naming" in (runtime / "release").read_text()
    assert game.read_bytes() == b"keep"
    print(role, "PASS", flush=True)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as work:
        for target in ("player", "server"):
            test(Path(work), target)
