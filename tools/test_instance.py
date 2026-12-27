"""Prepare and launch an isolated, offline single-player production client.

Downloads only public Minecraft/Fabric artifacts. Never reads launcher accounts.
"""
import argparse
import concurrent.futures
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import urllib.request
import uuid
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = Path(os.environ.get("LOCALAPPDATA", ROOT / ".local")) / "BladeCraft"
INSTANCE = BASE / "test-instance"
ENVIRONMENT = "production"
MC = "1.21.1"
LOADER = "0.16.10"
RESEARCH_LOADER = "0.19.3"
MARKER = ".bladecraft-test-instance"
HEADERS = {"User-Agent": "BladeCraft-TestInstance/1.0"}


def read_url(url):
    for attempt in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=25) as response:
                return response.read()
        except OSError:
            if attempt == 2:
                raise
            time.sleep(attempt + 1)


def get_json(url):
    return json.loads(read_url(url))


def fetch(url, dest, sha1=None):
    dest = Path(dest)
    if dest.exists() and (not sha1 or hashlib.sha1(dest.read_bytes()).hexdigest() == sha1):
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    # Reuse only verified public game files from the standard cache, read-only.
    caches = [BASE / "test-instance", Path(os.environ.get("APPDATA", "")) / ".minecraft"]
    try:
        relative = dest.relative_to(INSTANCE)
        for cache in caches:
            candidate = cache / relative
            if candidate != dest and sha1 and candidate.is_file() and hashlib.sha1(candidate.read_bytes()).hexdigest() == sha1:
                shutil.copyfile(candidate, dest)
                return dest
    except ValueError:
        pass
    try:
        data = read_url(url)
    except OSError as error:
        raise RuntimeError(f"Download failed: {url}") from error
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        raise ValueError(f"Checksum mismatch: {url}")
    dest.write_bytes(data)
    return dest


def allowed(rules):
    if not rules:
        return True
    result = False
    for rule in rules:
        system = rule.get("os", {})
        if system.get("name", "windows") != "windows":
            continue
        if system.get("arch") and system["arch"] not in ("x86_64", "amd64"):
            continue
        if rule.get("features"):
            continue
        result = rule["action"] == "allow"
    return result


def initialize():
    if INSTANCE.is_symlink() or INSTANCE.resolve() != INSTANCE:
        raise RuntimeError("Unexpected instance link")
    if INSTANCE.exists() and not (INSTANCE / MARKER).is_file():
        raise RuntimeError("Existing directory lacks the BladeCraft instance marker")
    INSTANCE.mkdir(parents=True, exist_ok=True)
    if not (INSTANCE / MARKER).exists():
        (INSTANCE / MARKER).write_text("BladeCraft isolated " + ENVIRONMENT + " instance\n", encoding="utf-8")


def prepare():
    initialize()
    manifest = get_json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
    vanilla = get_json(next(v["url"] for v in manifest["versions"] if v["id"] == MC))
    fabric = get_json(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{LOADER}/profile/json")
    tasks = []
    classpath = []
    natives = []
    for lib in vanilla["libraries"]:
        if not allowed(lib.get("rules")):
            continue
        name = lib["name"]
        if "natives-windows-" in name:
            continue
        artifact = lib.get("downloads", {}).get("artifact")
        if not artifact:
            continue
        target = INSTANCE / "libraries" / artifact["path"]
        tasks.append((artifact["url"], target, artifact.get("sha1")))
        classpath.append(target)
        if "natives-windows" in name:
            natives.append(target)
    for lib in fabric["libraries"]:
        group, artifact, version = lib["name"].split(":")[:3]
        path = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.jar"
        target = INSTANCE / "libraries" / path
        tasks.append((lib["url"].rstrip("/") + "/" + path, target, lib.get("sha1")))
        classpath.append(target)
    client = vanilla["downloads"]["client"]
    client_path = INSTANCE / "versions" / MC / f"{MC}.jar"
    tasks.append((client["url"], client_path, client["sha1"]))
    classpath.append(client_path)
    index = vanilla["assetIndex"]
    index_path = INSTANCE / "assets" / "indexes" / (index["id"] + ".json")
    fetch(index["url"], index_path, index["sha1"])
    assets = json.loads(index_path.read_text(encoding="utf-8"))
    for obj in assets["objects"].values():
        digest = obj["hash"]
        tasks.append((f"https://resources.download.minecraft.net/{digest[:2]}/{digest}",
                      INSTANCE / "assets" / "objects" / digest[:2] / digest, digest))
    tasks = list({str(t[1]): t for t in tasks}.values())
    print(f"Preparing {len(tasks)} public artifacts", flush=True)
    failures = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        futures = [pool.submit(fetch, *task) for task in tasks]
        for future in concurrent.futures.as_completed(futures):
            try:
                future.result()
            except Exception as error:
                failures.append(str(error))
    if failures:
        raise RuntimeError("Artifact preparation failed:\\n" + "\\n".join(failures))
    native_dir = INSTANCE / "natives"
    native_dir.mkdir(exist_ok=True)
    for path in natives:
        with zipfile.ZipFile(path) as archive:
            for entry in archive.namelist():
                if entry.lower().endswith(".dll"):
                    (native_dir / Path(entry).name).write_bytes(archive.read(entry))
    (INSTANCE / "launch.json").write_text(json.dumps({
        "main": fabric["mainClass"], "classpath": [str(p.relative_to(INSTANCE)) for p in classpath],
        "assetIndex": index["id"], "jvm": fabric.get("arguments", {}).get("jvm", [])
    }), encoding="utf-8")
    print(f"{ENVIRONMENT.capitalize()} client prepared", flush=True)


def install():
    initialize()
    jars = list((ROOT / "build" / "libs").glob("bladecraft-*.jar"))
    jars = [j for j in jars if not j.name.endswith(("-sources.jar", "-dev.jar"))]
    if len(jars) != 1:
        raise RuntimeError("Build exactly one production JAR first")
    mods = INSTANCE / "mods"
    if mods.is_symlink() or (mods.exists() and mods.resolve() != mods):
        raise RuntimeError("Unexpected mods link")
    mods.mkdir(exist_ok=True)
    allowed = {jars[0].name}
    if ENVIRONMENT == "research":
        manifest = json.loads((ROOT / "test-lab" / "research-mods.json").read_text(encoding="utf-8"))
        allowed.update(m["filename"] for m in manifest["mods"])
    if any(not p.is_file() or p.is_symlink() or p.name not in allowed for p in mods.iterdir()):
        raise RuntimeError("Unexpected files in dedicated mods directory; leaving them untouched")
    shutil.copyfile(jars[0], mods / jars[0].name)
    print("Installed production JAR into dedicated mods")


def install_research():
    if ENVIRONMENT != "research":
        raise RuntimeError("Research mods require --environment research")
    initialize()
    if not (INSTANCE / "launch.json").is_file():
        raise RuntimeError("Prepare the research instance first")
    manifest = json.loads((ROOT / "test-lab" / "research-mods.json").read_text(encoding="utf-8"))
    if (manifest["minecraft"] != MC or manifest["loader"] != "fabric"
            or manifest["loader_version"] != LOADER):
        raise RuntimeError("Research manifest targets a different game")
    ids = {m["project_id"] for m in manifest["mods"]}
    cache = INSTANCE / "research-cache"
    cache.mkdir(exist_ok=True)
    paths = []
    for mod in manifest["mods"]:
        if not set(mod["required"]).issubset(ids):
            raise RuntimeError("Research manifest lacks a required dependency")
        if Path(mod["filename"]).name != mod["filename"]:
            raise ValueError("Invalid mod filename")
        path = cache / mod["filename"]
        if not path.exists() or hashlib.sha512(path.read_bytes()).hexdigest() != mod["sha512"]:
            data = read_url(mod["url"])
            if hashlib.sha512(data).hexdigest() != mod["sha512"]:
                raise ValueError("Checksum mismatch for " + mod["project"])
            path.write_bytes(data)
        paths.append(path)
    install()
    for path in paths:
        shutil.copyfile(path, INSTANCE / "mods" / path.name)
    print("Installed pinned research group into isolated research instance")


def install_lab(world):
    initialize()
    if Path(world).name != world or world in (".", ".."):
        raise ValueError("Use a single world folder name")
    target = INSTANCE / "saves" / world
    if target.resolve() != target or not (target / "level.dat").is_file():
        raise RuntimeError("Dedicated test world not found")
    destination = target / "datapacks"
    if destination.exists() and destination.resolve() != destination:
        raise RuntimeError("Unexpected datapacks link")
    destination.mkdir(exist_ok=True)
    shutil.copyfile(ROOT / "build" / "lab" / "bladecraft-lab.zip", destination / "bladecraft-lab.zip")
    print("Installed lab data pack into dedicated test world")


def cached_mod(mod):
    """Pinned mod from the research manifest, verified by SHA-512 in the instance cache."""
    cache = INSTANCE / "research-cache"
    cache.mkdir(exist_ok=True)
    artifact = cache / mod["filename"]
    if not artifact.is_file() or hashlib.sha512(artifact.read_bytes()).hexdigest() != mod["sha512"]:
        data = read_url(mod["url"])
        if hashlib.sha512(data).hexdigest() != mod["sha512"]:
            raise ValueError("Checksum mismatch for " + mod["project"])
        artifact.write_bytes(data)
    return artifact


def build():
    # On Windows the project script also works around non-ASCII characters in the project path.
    if os.name == "nt":
        command = ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
                   str(ROOT / "tools" / "build-windows.ps1"), "build"]
    else:
        command = [str(ROOT / "gradlew"), "build"]
    if subprocess.run(command, cwd=ROOT).returncode != 0:
        sys.exit("Build failed; the game was not started")


def lab_jvm_arguments(companion, fabric_api, mode):
    # The companion and its only dependency are added beside the production mods, so the
    # dedicated `mods` directory keeps the player mod alone.
    return [f"-Dfabric.addMods={companion}{os.pathsep}{fabric_api}", f"-Dbladecraft.lab.autorun={mode}"]


def lab_check_args(mode="trail"):
    marker = INSTANCE / MARKER
    world = INSTANCE / "saves" / "BladeCraft Lab"
    if (ENVIRONMENT != "production" or INSTANCE.resolve() != INSTANCE or not marker.is_file()
            or marker.read_text(encoding="utf-8").strip() not in
            {"BladeCraft isolated test instance", "BladeCraft isolated production instance"}
            or world.resolve() != world or not (world / "level.dat").is_file()
            or not (world / "datapacks" / "bladecraft-lab.zip").is_file()):
        raise RuntimeError("Lab checks require the marked production instance and existing BladeCraft Lab")
    companion = ROOT / "build" / "lab" / "bladecraft-lab-client.jar"
    if not companion.is_file():
        raise RuntimeError("Build remapLabClientJar first")
    manifest = json.loads((ROOT / "test-lab" / "research-mods.json").read_text(encoding="utf-8"))
    fabric_api = next(m for m in manifest["mods"] if m["project"] == "fabric-api")
    return lab_jvm_arguments(companion, cached_mod(fabric_api), mode), [
        "--quickPlaySingleplayer", world.name]


def launch(lab_checks=False, lab_mode="trail"):
    extra_jvm, quick_play = lab_check_args(lab_mode) if lab_checks else ([], [])
    data = json.loads((INSTANCE / "launch.json").read_text(encoding="utf-8"))
    java = shutil.which("java")
    if not java:
        raise RuntimeError("Java 21 is required")
    natives = str(INSTANCE / "natives")
    offline_id = str(uuid.UUID(bytes=hashlib.md5(b"OfflinePlayer:BladeCraftTest").digest(), version=3))
    cp = os.pathsep.join(str(INSTANCE / p) for p in data["classpath"])
    jvm = [x for x in data["jvm"] if isinstance(x, str)]
    command = [java, "-Xmx2G", *jvm, *extra_jvm, f"-Djava.library.path={natives}",
               f"-Djna.tmpdir={natives}", f"-Dorg.lwjgl.system.SharedLibraryExtractPath={natives}",
               "-cp", cp, data["main"], "--username", "BladeCraftTest",
               "--version", f"fabric-{MC}", "--gameDir", str(INSTANCE),
               "--assetsDir", str(INSTANCE / "assets"), "--assetIndex", data["assetIndex"],
               "--uuid", offline_id, "--accessToken", "0", "--userType", "legacy",
               "--versionType", "release", *quick_play]
    subprocess.run(command, cwd=INSTANCE, check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=["prepare", "install", "research-mods", "lab", "launch"])
    parser.add_argument("--environment", choices=["production", "research"], default="production")
    parser.add_argument("--world")
    parser.add_argument("--lab-checks", action="store_true", help="Load the opt-in Test Lab companion and run one scenario")
    parser.add_argument("--lab-mode", choices=["trail", "watch"], default="trail")
    parser.add_argument("--no-build", action="store_true", help="Launch what is already installed")
    args = parser.parse_args()
    ENVIRONMENT = args.environment
    LOADER = RESEARCH_LOADER if ENVIRONMENT == "research" else "0.16.10"
    INSTANCE = BASE / ("test-instance" if ENVIRONMENT == "production" else "research-instance")
    if args.action == "prepare":
        prepare()
    elif args.action == "install":
        install()
    elif args.action == "research-mods":
        install_research()
    elif args.action == "lab":
        if not args.world:
            parser.error("lab requires --world")
        install_lab(args.world)
    else:
        if ENVIRONMENT == "production" and not args.no_build:
            build()
            if not (INSTANCE / "launch.json").is_file():
                prepare()
            install()
        launch(False if ENVIRONMENT != "production" else args.lab_checks, args.lab_mode)
