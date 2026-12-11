import json
import shutil
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

BOOTSTRAP_NAMES = (
    "Launcher.class",
    "Play.cmd",
    "Update-Client.ps1",
    "updates.url",
)

SERVER_FILES = (
    "brainout-server.jar",
    "CreateAccount.java",
    "CreateAccount.class",
    "new-player.json",
    "default-profile.json",
    "freeplay-bots.json",
    "freeplay-dropoff.json",
    "freeplay-maps.shuffle",
    "greetings-default.xml",
    "server-free.json",
    "server-settings.json",
    "zombie-set.json",
    "maps-set.json",
)


def copy(src, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)


def reset_dir(path):
    if path.exists():
        shutil.rmtree(path)
    path.mkdir(parents=True)


def assemble(game):
    player = ROOT / "player"
    host = ROOT / "server"

    for dest in (player, host):
        reset_dir(dest / "runtime")
        shutil.copytree(game / "runtime", dest / "runtime", dirs_exist_ok=True)
        copy(game / "LICENSE", dest / "LICENSE")

    for name in BOOTSTRAP_NAMES:
        copy(ROOT / "bootstrap" / name, player / name)

    reset_dir(player / "client")
    copy(game / "client/brainout-desktop.jar", player / "client/brainout-desktop.jar")
    reset_dir(player / "client/packages")

    for package in (game / "client/packages").glob("*.zip"):
        copy(package, player / "client/packages" / package.name)

    for name in ("Start-Server.cmd", "Stop-Server.cmd", "Create-Account.cmd",
                 "Backup-Accounts.cmd", "Backup-Accounts.ps1",
                 "Manage-Accounts.cmd", "Manage-Accounts.ps1"):
        copy(game / name, host / name)

    (host / "server").mkdir(parents=True, exist_ok=True)
    reset_dir(host / "server/maps")
    reset_dir(host / "server/packages")

    for name in SERVER_FILES:
        copy(game / "server" / name, host / "server" / name)

    for pattern, folder in (("*.map", "maps"), ("*.zip", "packages")):
        for source in (game / "server" / folder).glob(pattern):
            copy(source, host / "server" / folder / source.name)

    manifest = json.loads((ROOT / "manifest.json").read_text("utf-8"))
    version = manifest["version"]

    for path in (player / "build-version.txt", host / "build-version.txt"):
        path.write_text(version + "\n", "utf-8")

    with zipfile.ZipFile(ROOT / "BrainOut-Update-Windows.zip", "w", zipfile.ZIP_DEFLATED) as archive:
        for name in BOOTSTRAP_NAMES:
            archive.write(ROOT / "bootstrap" / name, name)
