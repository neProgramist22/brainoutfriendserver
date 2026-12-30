"""Build, sign and publish an update release from this machine.

The private signing key is read from --key or BRAINOUT_SIGN_KEY and must be outside the repository.
Only manifests, their signatures and client objects are committed; the key never is.
"""
import argparse
import importlib.util
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / "tools"
TAG = re.compile(r"v\d+\.\d+(?:\.\d+)?")
MODULUS = re.compile(r"\$ManifestModulus\s*=\s*'([^']+)'")
UPDATERS = (ROOT / "bootstrap/Update-Client.ps1", ROOT / "server/Update-Server.ps1")
RELEASE_PATHS = ("server/server/client.sha256", "self/", "manifest.json", "manifest.json.sig", "server-manifest.json", "server-manifest.json.sig", "objects/")
BRANCH = "client-updates"


def load(name):
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), TOOLS / (name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def run(*cmd, capture=False):
    print("$ " + " ".join(str(part) for part in cmd))
    return subprocess.run([str(part) for part in cmd], cwd=ROOT, check=True,
                          capture_output=capture, text=True)


def git(*args):
    return run("git", *args, capture=True).stdout


def updater_modulus(path):
    match = MODULUS.search(path.read_text("utf-8-sig"))
    if not match:
        raise SystemExit(f"ManifestModulus not found in {path}")
    return match.group(1)


def check_key(key, java, signer_dir):
    out = run(java, "-cp", signer_dir, "ManifestSigner", "pub", key, capture=True).stdout
    modulus = re.search(r"MODULUS=(\S+)", out).group(1)
    for updater in UPDATERS:
        if updater_modulus(updater) != modulus:
            raise SystemExit(f"Signing key does not match the public key in {updater.relative_to(ROOT)}")


def check_clean():
    dirty = git("status", "--porcelain").splitlines()
    if dirty:
        raise SystemExit("Commit or stash all changes before publishing:\n" + "\n".join(dirty))


def check_identity():
    for key in ("user.name", "user.email"):
        if subprocess.run(["git", "config", key], cwd=ROOT, capture_output=True).returncode != 0:
            raise SystemExit(f"git {key} is not set; run: git config {key} VALUE")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--tag", required=True, help="release tag, for example v1.0.2")
    parser.add_argument("--key", type=Path, default=os.environ.get("BRAINOUT_SIGN_KEY"),
                        help="private key file (or set BRAINOUT_SIGN_KEY); must be outside the repository")
    parser.add_argument("--game", type=Path, help="tested client folder; omit if the client did not change")
    parser.add_argument("--java", default=os.environ.get("BRAINOUT_JAVA", "java"))
    parser.add_argument("--javac", default=os.environ.get("BRAINOUT_JAVAC", "javac"))
    parser.add_argument("--push", action="store_true", help="push the branch and the tag to GitHub")
    parser.add_argument("--runtime", type=Path, help="New Windows runtime from build-runtime.ps1")
    args = parser.parse_args()

    if not TAG.fullmatch(args.tag):
        raise SystemExit("Tag must look like v1.1 or v1.0.2")
    if not args.key:
        raise SystemExit("Pass --key or set BRAINOUT_SIGN_KEY")
    key = Path(args.key).resolve()
    if not key.is_file():
        raise SystemExit(f"Key not found: {key}")
    if key.is_relative_to(ROOT):
        raise SystemExit("The signing key must be outside the repository")
    if args.tag in git("tag", "--list").split():
        raise SystemExit(f"Tag {args.tag} already exists")
    check_clean()
    check_identity()

    with tempfile.TemporaryDirectory() as temp:
        run(args.javac, "-encoding", "UTF-8", "-d", temp, TOOLS / "ManifestSigner.java")
        check_key(key, args.java, temp)
        sign = lambda manifest: run(args.java, "-cp", temp, "ManifestSigner", "sign",
                                    manifest, key, str(manifest) + ".sig")

        if args.game:
            build = load("build")
            build.build(args.game.resolve(), prune=True)
            sign(ROOT / "manifest.json")

        boot = load("bootfiles")
        if args.runtime:
            boot.pack(args.runtime.resolve())
        boot.sign(key, args.java, temp)
        load("build-server").build(sign_key=key, signer_dir=temp, java=args.java)

    run(sys.executable, TOOLS / "check.py")

    run("git", "add", "-A", "--", *RELEASE_PATHS)
    staged = subprocess.run(["git", "diff", "--cached", "--quiet"], cwd=ROOT).returncode != 0
    if staged:
        run("git", "commit", "-m", f"Release {args.tag}")
    else:
        print("Manifests are unchanged, nothing to commit.")
    run("git", "tag", "-a", args.tag, "-m", f"BrainOut {args.tag}")

    if args.push:
        run("git", "push", "--atomic", "origin", f"HEAD:{BRANCH}", args.tag)
        print(f"Published {args.tag}. The release workflow will build the archives.")
    else:
        print(f"Tag {args.tag} created locally. Run with --push to publish it.")


if __name__ == "__main__":
    main()
