"""Compare packaged classes and resources with the current releases."""
import json
from pathlib import Path
from zipfile import ZipFile

root = Path(__file__).resolve().parents[1]


def resource(archive, name):
    data = archive.read(name)
    if name == "META-INF/MANIFEST.MF":
        return sorted(line for line in data.splitlines() if not line.startswith(b"Implementation-Timestamp:"))
    if name.endswith(".json"):
        return json.loads(data)
    if name.endswith((".txt", ".toml", ".cfg", ".MF", ".mcmeta", ".accesswidener")):
        return data.replace(b"\r\n", b"\n")
    return data


def entries(archive):
    return {name for name in archive.namelist() if not name.endswith("/")}


version = json.loads((root / "fabric/src/main/resources/fabric.mod.json").read_bytes())["version"]
for loader in ("fabric", "forge"):
    name = f"yblk_ships-{loader}-1.20.1-{version}.jar"
    with ZipFile(root / "release" / name) as old, ZipFile(root / loader / "build/libs" / name) as new:
        missing = entries(old) - entries(new)
        extra = entries(new) - entries(old)
        changed = {n for n in entries(old) & entries(new)
                   if resource(old, n) != resource(new, n)}
        print(loader, len(entries(new)), "entries", len(missing), "missing",
              len(extra), "extra", len(changed), "changed files")
        if missing or extra or changed:
            raise SystemExit(sorted(missing | extra | changed)[:20])

