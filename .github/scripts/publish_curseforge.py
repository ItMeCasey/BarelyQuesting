#!/usr/bin/env python3
"""Uploads the Barely Questing jars to CurseForge: one jar per loader and Minecraft version (ten jars).

Usage:
  publish_curseforge.py --jars DIR --version 2026.11.1 --changelog-file notes.md [--release-type beta] [--dry-run]
  publish_curseforge.py --list-versions

DIR holds barelyquesting-<loader>-mc<minecraft>-<version>.jar files. The two loader builds of one Minecraft version use the same
class names for different code, so they cannot be merged into one jar and are uploaded as separate files. The upload token
is read from the CURSEFORGE_TOKEN environment variable and is never printed. Only the Python standard library is used.
"""
import argparse
import json
import os
import sys
import urllib.error
import re
import urllib.request
import uuid
import zipfile
from pathlib import Path

# CurseForge project id (set by the Project Manager).
PROJECT_ID = 1794334
API = "https://minecraft.curseforge.com/api"

# Minecraft version -> Java version name on CurseForge
MINECRAFT = {
    "1.20.1": "Java 17",
    "1.21.1": "Java 21",
    "26.1.2": "Java 25",
    "26.2": "Java 25",
    "26.3": "Java 25",
}
LOADERS = ("Forge", "NeoForge")
RELEASE_TYPES = ("alpha", "beta", "release")
ROOT = Path(__file__).resolve().parents[2]


def module_versions():
    """Every mod_version found in the modules' gradle.properties files."""
    found = set()
    for props in ROOT.glob("*/gradle.properties"):
        for line in props.read_text(encoding="utf-8").splitlines():
            if line.startswith("mod_version="):
                found.add(line.split("=", 1)[1].strip())
    return found


def builds_at(version, only=()):
    """The (Minecraft version, loader) builds whose own layer carries this mod_version, limited to the layers in ``only`` if given.

    A release only uploads those: a layer that was not bumped to the tag's version is left out and named in the log, so a tag can
    never publish an older build under a newer version number.
    """
    unknown = set(only) - {f"{loader.lower()}-{mc}" for mc in MINECRAFT for loader in LOADERS}
    if unknown:
        sys.exit(f"--only names unknown layers: {sorted(unknown)}")
    ready = []
    for minecraft in MINECRAFT:
        for loader in LOADERS:
            layer = f"{loader.lower()}-{minecraft}"
            carried = None
            props = ROOT / layer / "gradle.properties"
            if props.is_file():
                for line in props.read_text(encoding="utf-8").splitlines():
                    if line.startswith("mod_version="):
                        carried = line.split("=", 1)[1].strip()
            if only and layer not in only:
                print(f"skipping {layer}: not in --only")
            elif carried == version:
                ready.append((minecraft, loader))
            else:
                print(f"skipping {layer}: it carries {carried or 'no version'}, not {version}")
    return ready


def jar_versions(jar):
    """The version written into each loader metadata file inside a jar (mods.toml and neoforge.mods.toml)."""
    found = {}
    with zipfile.ZipFile(jar) as z:
        for name in ("META-INF/mods.toml", "META-INF/neoforge.mods.toml"):
            if name in z.namelist():
                text = z.read(name).decode("utf-8")
                match = re.search(r'^version\s*=\s*"([^"]+)"', text, re.MULTILINE)
                found[name] = match.group(1) if match else None
    return found


def token():
    value = os.environ.get("CURSEFORGE_TOKEN", "")
    if not value:
        sys.exit("CURSEFORGE_TOKEN is not set")
    return value


def request(url, data=None, headers=None):
    req = urllib.request.Request(url, data=data, headers={"X-Api-Token": token(), **(headers or {})})
    try:
        with urllib.request.urlopen(req, timeout=120) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        body = error.read().decode("utf-8", "replace")[:500]
        sys.exit(f"CurseForge answered {error.code} for {url}: {body}")


def resolve(versions, name):
    matches = [v for v in versions if v["name"] == name]
    if not matches:
        close = sorted({v["name"] for v in versions if name.split(".")[0] in v["name"]})[:15]
        sys.exit(f"CurseForge has no game version named '{name}'. Similar names: {close}")
    return matches[0]["id"]


def multipart(fields, file_field, path, name):
    boundary = uuid.uuid4().hex
    parts = []
    for field, value in fields.items():
        parts.append((f"--{boundary}\r\nContent-Disposition: form-data; name=\"{field}\"\r\n"
                      f"Content-Type: application/json\r\n\r\n{value}\r\n").encode("utf-8"))
    parts.append((f"--{boundary}\r\nContent-Disposition: form-data; name=\"{file_field}\"; filename=\"{name}\"\r\n"
                  "Content-Type: application/java-archive\r\n\r\n").encode("utf-8"))
    parts.append(path.read_bytes())
    parts.append(f"\r\n--{boundary}--\r\n".encode("utf-8"))
    return b"".join(parts), f"multipart/form-data; boundary={boundary}"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jars", type=Path)
    parser.add_argument("--version")
    parser.add_argument("--only", default="", help="comma-separated layers to upload, for example neoforge-26.3 (default: all at --version)")
    parser.add_argument("--changelog-file", type=Path)
    parser.add_argument("--release-type", default="beta", choices=RELEASE_TYPES)
    parser.add_argument("--dry-run", action="store_true", help="resolve everything and show the plan without uploading")
    parser.add_argument("--list-versions", action="store_true", help="print the game versions CurseForge knows (read only)")
    args = parser.parse_args()

    if args.list_versions:
        for v in request(f"{API}/game/versions"):
            print(v["id"], v["name"])
        return
    if not (args.jars and args.version and args.changelog_file):
        parser.error("--jars, --version and --changelog-file are required")
    only = [layer.strip() for layer in args.only.split(",") if layer.strip()]
    builds = builds_at(args.version, only)
    if not builds:
        sys.exit(f"No layer has mod_version {args.version}")

    versions = request(f"{API}/game/versions")
    changelog = args.changelog_file.read_text(encoding="utf-8")
    plan = []
    for minecraft, loader in builds:
        java = MINECRAFT[minecraft]
        jar = args.jars / f"barelyquesting-{loader.lower()}-mc{minecraft}-{args.version}.jar"
        if not jar.is_file():
            sys.exit(f"Missing jar {jar}")
        inside = jar_versions(jar)
        # NeoForge 1.20.1 still reads mods.toml
        wanted = "META-INF/mods.toml" if loader == "Forge" or minecraft == "1.20.1" else "META-INF/neoforge.mods.toml"
        if inside != {wanted: args.version}:
            sys.exit(f"{jar.name} does not carry version {args.version} in its loader metadata: {inside}")
        ids = [resolve(versions, minecraft), resolve(versions, loader), resolve(versions, "Client"), resolve(versions, "Server")]
        try:
            ids.append(resolve(versions, java))
        except SystemExit:
            print(f"note: CurseForge has no '{java}', uploading {minecraft} without a Java version")
        plan.append((jar, ids, f"Barely Questing {args.version} (Minecraft {minecraft} {loader})"))

    for jar, ids, title in plan:
        print(f"{title}: {jar.name} ({jar.stat().st_size // 1024} KiB) game version ids {ids}, {args.release_type}")
    if args.dry_run:
        print("dry run: nothing uploaded")
        return

    if not PROJECT_ID:
        sys.exit("PROJECT_ID is 0: create the CurseForge project and put its id in this script first")
    for jar, ids, title in plan:
        metadata = json.dumps({
            "changelog": changelog,
            "changelogType": "markdown",
            "displayName": title,
            "gameVersions": ids,
            "releaseType": args.release_type,
        })
        body, content_type = multipart({"metadata": metadata}, "file", jar, jar.name)
        result = request(f"{API}/projects/{PROJECT_ID}/upload-file", data=body, headers={"Content-Type": content_type})
        print(f"uploaded {jar.name} as file id {result.get('id')}")


if __name__ == "__main__":
    main()
