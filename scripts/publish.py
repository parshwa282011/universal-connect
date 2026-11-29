#!/usr/bin/env python3
"""Upload release jars to Modrinth and/or CurseForge. Uses only the standard library (Python 3.11+).

Normally run by .github/workflows/publish.yml (trigger it with scripts/publish.sh).
It can also run locally:

    MODRINTH_TOKEN=... MODRINTH_PROJECT_ID=... CURSEFORGE_TOKEN=... CURSEFORGE_PROJECT_ID=... \
    python3 scripts/publish.py --tag alpha-0.2.0-1a2b3c4 --dist <dir with jars> [--dry-run]

Each jar (one per Minecraft node x loader) becomes one version/file on each platform:
  * version number: "1.0.0" for main releases, "alpha-0.2.0" for alpha releases
  * game versions:  mod.mc_releases of that node in stonecutter.properties.toml
  * loaders:        Fabric jars are also tagged Quilt (Quilt runs Fabric mods)
  * dependencies:   Fabric jars require Fabric API
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import tomllib
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
USER_AGENT = "universal-connect-publisher/1.0"
TAG_RE = re.compile(r"^(?:(alpha|beta)-)?(\d+\.\d+\.\d+)(?:-[0-9a-f]{7,40})?$")
JAR_RE = re.compile(r"^universalconnect-(fabric|neoforge)-(.+)\+([0-9][0-9.]*)\.jar$")

MODRINTH_API = "https://api.modrinth.com/v2"
CURSEFORGE_API = "https://minecraft.curseforge.com/api"
FABRIC_API_MODRINTH_ID = "P7dR8mSH"
LOADER_NAMES = {"fabric": ["Fabric", "Quilt"], "neoforge": ["NeoForge"]}
MODRINTH_LOADERS = {"fabric": ["fabric", "quilt"], "neoforge": ["neoforge"]}


def fail(msg: str) -> None:
    print(f"::error::{msg}" if os.environ.get("GITHUB_ACTIONS") else f"error: {msg}", file=sys.stderr)
    sys.exit(1)


# ── HTTP helpers ──────────────────────────────────────────────────────────────
def request(method: str, url: str, headers: dict[str, str], body: bytes | None = None) -> object:
    req = urllib.request.Request(url, data=body, method=method, headers={"User-Agent": USER_AGENT, **headers})
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            data = resp.read()
            return json.loads(data) if data else None
    except urllib.error.HTTPError as e:
        fail(f"{method} {url} -> HTTP {e.code}: {e.read().decode(errors='replace')[:2000]}")


def multipart(fields: dict[str, str], files: dict[str, Path]) -> tuple[bytes, str]:
    boundary = uuid.uuid4().hex
    out = bytearray()
    for name, value in fields.items():
        out += f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"\r\n'.encode()
        out += b"Content-Type: application/json\r\n\r\n" + value.encode() + b"\r\n"
    for name, path in files.items():
        out += f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"; filename="{path.name}"\r\n'.encode()
        out += b"Content-Type: application/java-archive\r\n\r\n" + path.read_bytes() + b"\r\n"
    out += f"--{boundary}--\r\n".encode()
    return bytes(out), f"multipart/form-data; boundary={boundary}"


# ── Release metadata ──────────────────────────────────────────────────────────
def platform_version(tag: str) -> tuple[str, str]:
    """('1.0.0', 'release') for main, ('alpha-0.2.0', 'alpha') for alpha. Beta is rejected."""
    m = TAG_RE.match(tag)
    if not m:
        fail(f"'{tag}' is not a release tag")
    channel, number = m.group(1), m.group(2)
    if channel == "beta":
        fail("Beta releases are GitHub-only and are not published to Modrinth/CurseForge")
    return (f"alpha-{number}", "alpha") if channel == "alpha" else (number, "release")


def collect_jars(dist: Path) -> list[dict]:
    props = tomllib.loads((ROOT / "stonecutter.properties.toml").read_text())
    jars = []
    for path in sorted(dist.rglob("*.jar")):
        if path.name.endswith("-sources.jar"):
            continue
        m = JAR_RE.match(path.name)
        if not m:
            fail(f"Unexpected jar name: {path.name}")
        loader, _, node = m.groups()
        releases = props.get(node, {}).get("mod", {}).get("mc_releases")
        if not releases:
            fail(f"No mod.mc_releases for [\"{node}\"] in stonecutter.properties.toml")
        jars.append({"path": path, "loader": loader, "node": node, "game_versions": list(releases)})
    if not jars:
        fail(f"No jars found in {dist}")
    return jars


def display_name(version: str, jar: dict) -> str:
    gv = jar["game_versions"]
    span = gv[0] if len(gv) == 1 else f"{gv[0]}-{gv[-1]}"
    return f"{version} ({'Fabric' if jar['loader'] == 'fabric' else 'NeoForge'} {span})"


# ── Modrinth ──────────────────────────────────────────────────────────────────
def publish_modrinth(jars: list[dict], version: str, vtype: str, changelog: str, dry: bool) -> None:
    token, project = os.environ.get("MODRINTH_TOKEN"), os.environ.get("MODRINTH_PROJECT_ID")
    if not (token and project) and not dry:
        fail("MODRINTH_TOKEN and MODRINTH_PROJECT_ID must be set")
    for jar in jars:
        data = {
            "project_id": project,
            "name": display_name(version, jar),
            "version_number": version,
            "changelog": changelog,
            "dependencies": [{"project_id": FABRIC_API_MODRINTH_ID, "dependency_type": "required"}]
            if jar["loader"] == "fabric" else [],
            "game_versions": jar["game_versions"],
            "version_type": vtype,
            "loaders": MODRINTH_LOADERS[jar["loader"]],
            "featured": vtype == "release",
            "status": "listed",
            "file_parts": ["file"],
            "primary_file": "file",
        }
        print(f"[modrinth] {jar['path'].name}: {data['name']} {data['game_versions']} {data['loaders']}")
        if dry:
            continue
        body, ctype = multipart({"data": json.dumps(data)}, {"file": jar["path"]})
        res = request("POST", f"{MODRINTH_API}/version", {"Authorization": token, "Content-Type": ctype}, body)
        print(f"[modrinth]   -> version id {res.get('id') if isinstance(res, dict) else res}")


# ── CurseForge ────────────────────────────────────────────────────────────────
def curseforge_version_ids(token: str) -> dict[tuple[str, str], int]:
    """Map (kind, name) -> CurseForge game-version id, kind in {minecraft, loader, environment}."""
    headers = {"X-Api-Token": token}
    types = request("GET", f"{CURSEFORGE_API}/game/version-types", headers)
    versions = request("GET", f"{CURSEFORGE_API}/game/versions", headers)
    kind_of: dict[int, str] = {}
    for t in types:
        slug = t["slug"]
        if slug.startswith("minecraft-"):
            kind_of[t["id"]] = "minecraft"
        elif slug == "modloader":
            kind_of[t["id"]] = "loader"
        elif slug == "environment":
            kind_of[t["id"]] = "environment"
    ids: dict[tuple[str, str], int] = {}
    for v in versions:
        kind = kind_of.get(v["gameVersionTypeID"])
        if kind:
            ids.setdefault((kind, v["name"]), v["id"])
    return ids


def publish_curseforge(jars: list[dict], version: str, vtype: str, changelog: str, dry: bool) -> None:
    token, project = os.environ.get("CURSEFORGE_TOKEN"), os.environ.get("CURSEFORGE_PROJECT_ID")
    if not (token and project):
        if dry:
            print("[curseforge] no CURSEFORGE_TOKEN/CURSEFORGE_PROJECT_ID: skipping version-id lookup in dry run")
            for jar in jars:
                print(f"[curseforge] {jar['path'].name}: {display_name(version, jar)}")
            return
        fail("CURSEFORGE_TOKEN and CURSEFORGE_PROJECT_ID must be set")

    ids = curseforge_version_ids(token)
    for jar in jars:
        wanted = [("minecraft", gv) for gv in jar["game_versions"]]
        wanted += [("loader", name) for name in LOADER_NAMES[jar["loader"]]]
        wanted += [("environment", "Client")]
        missing = [name for name in wanted if name not in ids]
        if missing:
            fail(f"CurseForge has no game version(s) {missing} for {jar['path'].name}")
        metadata = {
            "changelog": changelog,
            "changelogType": "markdown",
            "displayName": display_name(version, jar),
            "gameVersions": [ids[w] for w in wanted],
            "releaseType": vtype,
        }
        if jar["loader"] == "fabric":
            metadata["relations"] = {"projects": [{"slug": "fabric-api", "type": "requiredDependency"}]}
        print(f"[curseforge] {jar['path'].name}: {metadata['displayName']} {wanted}")
        if dry:
            continue
        body, ctype = multipart({"metadata": json.dumps(metadata)}, {"file": jar["path"]})
        res = request("POST", f"{CURSEFORGE_API}/projects/{project}/upload-file",
                      {"X-Api-Token": token, "Content-Type": ctype}, body)
        print(f"[curseforge]   -> file id {res.get('id') if isinstance(res, dict) else res}")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--tag", required=True, help="GitHub release tag, e.g. 1.0.0 or alpha-0.2.0-1a2b3c4")
    ap.add_argument("--dist", required=True, type=Path, help="directory containing the release jars")
    ap.add_argument("--changelog", type=Path, help="markdown changelog (default: link to the GitHub release)")
    ap.add_argument("--platforms", choices=["both", "modrinth", "curseforge"], default="both")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    version, vtype = platform_version(args.tag)
    jars = collect_jars(args.dist)
    changelog = args.changelog.read_text().strip() if args.changelog and args.changelog.exists() else ""
    if not changelog:
        changelog = f"Release {args.tag}."
    print(f"Publishing {args.tag} as '{version}' ({vtype}), {len(jars)} jars{' [DRY RUN]' if args.dry_run else ''}")

    if args.platforms in ("both", "modrinth"):
        publish_modrinth(jars, version, vtype, changelog, args.dry_run)
    if args.platforms in ("both", "curseforge"):
        publish_curseforge(jars, version, vtype, changelog, args.dry_run)
    print("Done.")


if __name__ == "__main__":
    main()
