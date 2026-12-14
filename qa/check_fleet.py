"""Check the fleet UV scale, material variants and model references in a built JAR."""
import json
from math import dist
import struct
from pathlib import Path

WOODS = "oak spruce birch jungle acacia dark_oak cherry mangrove bamboo warped crimson".split()
MODELS = ("brig raider_brig coaster fishing_launch drakkar sailing_sloop "
          "sailing_sloop_construction rowing_dinghy windlass").split()
ROOT = "assets/yblk_ships/"
ENTITY = ROOT + "textures/entity/"
BLOCKS = {"oak_log.png", "stripped_oak_log.png", "oak_planks.png"}


def dimensions(archive, path):
    with archive.open(path) as png:
        return struct.unpack(">II", png.read(24)[16:])


def check_strakes(meshes):
    hull, = [m for m in meshes if m["part"] == "fixed" and m["stage"] == 0]
    floor, = [m for m in meshes if m["part"] == "floor"]
    for mesh, expected in ((hull, 28), (floor, 2)):
        # Edges across each longitudinal strip must have identical UVs at both ends.
        edges = {}
        v = mesh["vertices"]
        for start in range(0, len(v), 20):
            quad = [v[j:j+5] for j in range(start, start+20, 5)]
            for a, b in zip(quad, quad[1:] + quad[:1]):
                if a[2] != b[2] or abs(a[2]) not in (18, 36):
                    continue
                # At the two ends of the floor the material changes to hull planks.
                if abs(a[2]) == 36 and a[1] == b[1] == 7 and a[0]*b[0] < 0:
                    continue
                a, b = sorted((a, b))
                edges.setdefault((*a[:3], *b[:3]), []).append(a[3:] + b[3:])
        assert len(edges) == expected
        for edge, pair in edges.items():
            assert len(pair) == 2 and pair[0] == pair[1], (edge, pair)


def check_coaster(meshes):
    rails = set()
    for mesh in meshes:
        v = mesh["vertices"]
        if mesh["part"] == "outer_hull":
            for x, y, z in zip(v[::5], v[1::5], v[2::5]):
                # The lower platform must stay inside the angled bow planking.
                if 35 < z < 85 and y <= 5.2:
                    assert abs(x) + .586*z < 58.45, (x, y, z)
        if mesh["part"] != "fixed" or not mesh["texture"].endswith("/dark.png"):
            continue
        for start in range(0, len(v), 20):
            quad = [v[j:j+5] for j in range(start, start+20, 5)]
            if not all(abs(p[1]-30.5) < .01 for p in quad):
                continue
            for a, b in zip(quad, quad[1:] + quad[:1]):
                if abs(a[2]-b[2]) > 50:
                    rails.add(a[0] > 0)
                    assert abs(a[4]-b[4])*16 < .01, (a, b)
    assert rails == {False, True}


def check_deck(name, mesh, quad):
    if name == "coaster" and mesh["part"] != "cabin_floor":
        # The main deck is flat forward of the hatch and rises toward the cabin.
        for x, y, z, *_ in quad:
            if z > 0:
                assert abs(x) + .586*z < 60.401, (x, y, z)
            assert abs(y - (13.42 + max(0, -25.443-z)/8)) < .01, (name, x, y, z)
    for a, b in zip(quad, quad[1:] + quad[:1]):
        # A vertical riser or an end cap belongs to the underlying timbers.
        assert abs(a[1]-b[1]) <= .4*dist(a[:3], b[:3]) + .001, (name, a, b)


def check_fleet(archive):
    source = Path(__file__).resolve().parents[1] / "common/src/main/resources"
    expected = {p.relative_to(source).as_posix() for p in (source / ROOT / "textures").rglob("*.png")}
    packaged = {p for p in archive.namelist() if p.startswith(ROOT + "textures/") and p.endswith(".png")}
    assert packaged == expected, sorted(packaged ^ expected)
    for path in expected:
        assert archive.read(path) == (source / path).read_bytes(), path
    for wood in WOODS:
        for style in ("soft", "dark", "deck"):
            path = ENTITY + f"wood/{wood}/{style}.png"
            assert dimensions(archive, path) == ((512, 160) if style == "deck" else (16, 16)), path
        for slot in range(16, 21):
            archive.getinfo(ENTITY + f"watercraft/brig/{wood}/{slot}.png")
        folder = "" if wood == "spruce" else wood + "/"
        for slot in (15, 19):
            archive.getinfo(ENTITY + f"watercraft/coaster/{folder}surface_{slot}.png")
    for path in archive.namelist():
        assert not any(key in path for key in ("TestSailingShip", "OutriggerEntityModel", "PaintedTexture",
                                                "/watercraft/test.png", "/watercraft/construction.png", "/surface_13.png")), path
    brig_bows = {}
    for name in MODELS:
        scale = 1.5 if name == "drakkar" else 1
        model = ROOT + f"geometry/{name}.json"
        assert archive.read(model) == (source / model).read_bytes(), model
        meshes = json.loads(archive.read(model))
        if name in ("brig", "raider_brig"):
            # Compare the exposed stem, support and bowsprit independently of batching.
            bow = []
            for mesh in meshes:
                if mesh["stage"] not in (1, 3):
                    continue
                vertices = mesh["vertices"]
                for start in range(0, len(vertices), 20):
                    face = tuple(tuple(vertices[k:k+3]) for k in range(start, start+20, 5))
                    if max(z for x,y,z in face) > 165 and max(y for x,y,z in face) < 62:
                        bow.append(face)
            assert bow, name
            brig_bows[name] = sorted(bow)
            if len(brig_bows) == 2:
                assert brig_bows["brig"] == brig_bows["raider_brig"], "Brig bow profiles differ"
        if name == "coaster":
            check_coaster(meshes)
        if name == "drakkar":
            check_strakes(meshes)
        if name in ("brig", "raider_brig", "coaster"):
            gears = [m for m in meshes if m["part"] == "trim_gear"]
            assert len(gears) == 4 and all(m["texture"].endswith(("/dark.png", "/stripped_oak_log.png")) for m in gears)
        if name.startswith("sailing_sloop"):
            teeth, = [m for m in meshes if m["part"] == "trim" and m["texture"].endswith("/5.png")]
            assert len(teeth["vertices"]) == 12 * 6 * 20
        checked = 0
        for mesh in meshes:
            texture = mesh["texture"]
            if texture.startswith("yblk_ships:"):
                path = ROOT + texture.split(":", 1)[1]
                archive.getinfo(path)
                if "/wood/oak/" not in path and not (name.endswith("brig") and mesh.get("stage") == 7):
                    continue
                width, height = dimensions(archive, path)
            elif texture.split("/")[-1] in BLOCKS:
                width = height = 16
            else:
                continue
            vertices = mesh["vertices"]
            for start in range(0, len(vertices), 20):
                quad = [vertices[j:j+5] for j in range(start, start+20, 5)]
                if texture.endswith("/deck.png"):
                    check_deck(name, mesh, quad)
                for a, b in zip(quad, quad[1:] + quad[:1]):
                    pixels = dist((a[3]*width, a[4]*height), (b[3]*width, b[4]*height))
                    assert abs(pixels - dist(a[:3], b[:3])*scale) < .001, (name, texture, start, pixels)
                checked += 1
        assert checked > 0, name
