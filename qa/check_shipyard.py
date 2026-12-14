"""Regression checks for split panels, transom joints and frame selection shapes."""
from collections import defaultdict
import json
from math import dist
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1] / "common/src/main"
ASSETS = ROOT / "resources/assets/yblk_ships"
# Level interfaces between completed floors and the next stage's cabin walls.
SILLS = {"brig": {27}, "coaster": {21, 22}}


def inspect(name):
    meshes = json.loads((ASSETS / "geometry" / (name + ".json")).read_bytes())
    if name == "sailing_sloop_construction":
        frame, = [mesh for mesh in meshes if mesh["part"] == "yard_frame"]
        assert frame["buildStep"] == 0 and frame["texture"].endswith("/stripped_oak_log.png")
        assert frame["bakedGrain"]
        points = frame["vertices"]
        assert len(points) % 120 == 0 and len(points) >= 120
        for i in range(0, len(points), 120):
            beam = points[i:i+120]
            sides = defaultdict(int)
            for j in range(0, 120, 20):
                face = [beam[k:k+5] for k in range(j, j+20, 5)]
                for a, b in zip(face, face[1:] + face[:1]):
                    sides[tuple(sorted((tuple(a[:3]), tuple(b[:3]))))] += 1
                    assert abs(dist(a[:3], b[:3]) - 16 * dist(a[3:], b[3:])) < 0.001
            assert len(sides) == 12 and set(sides.values()) == {2}
        print("Sloop frame:", len(points) // 120, "closed beams at 16 pixels per block")
    edges = defaultdict(list)
    for mesh in meshes:
        vertices = mesh["vertices"]
        assert len(vertices) % 20 == 0
        step = mesh.get("buildStep", mesh.get("stage"))
        if name == "coaster":
            # The transom now uses opaque repeating tiles, never a transparent atlas.
            assert not mesh["texture"].endswith("/surface_13.png")
            if mesh["part"] == "outer_hull":
                assert mesh["texture"].endswith(("/soft.png", "/dark.png"))
        if mesh["part"] == "yard_frame":
            continue
        for start in range(0, len(vertices), 20):
            corners = [tuple(round(v, 3) for v in vertices[i:i+3])
                       for i in range(start, start+20, 5)]
            for a, b in zip(corners, corners[1:] + corners[:1]):
                if a != b:
                    edges[tuple(sorted((a, b)))].append(max(1, step))
    for (a, b), steps in edges.items():
        if len(steps) == 2 and steps[0] != steps[1]:
            assert (a[1] == b[1] and a[1] in SILLS.get(name, set())
                    and max(a[2], b[2]) < 0 and sorted(steps) == [1, 2]), (name, a, b, steps)
    if name == "coaster":
        for side in (-1, 1):
            # The dark transom, two planks and their return share a line,
            # but the joints of the individual boards are staggered.
            for start, end in [(22.1, 34), (34, 35.5), (22.05, 34.9), (34.9, 36.225), (22.05, 36.225)]:
                joint = tuple(sorted(((start*side, 10.5, -90.1), (end*side, 10.5, -90.1))))
                assert edges[joint] == [1], joint
    print(name, len(edges), "edges checked")


def frames():
    java = (ROOT / "java/com/yab1oko/yblkships/common/block/FrameTimber.java").read_text()
    for key, path in (("FULL", "_full"), ("FLAT", "/flat/frame"), ("INNER", "/angled/inner"),
                      ("OUTER", "/angled/outer"), ("STRAIGHT", "/angled/straight")):
        model = json.loads((ASSETS / ("models/block/watercraft_frame" + path + ".json")).read_bytes())
        boxes = java.split(key + " = frame(", 1)[1].split(");", 1)[0]
        assert [int(x) for x in re.findall(r"\d+", boxes)] == [
            x for el in model["elements"] for x in el["from"] + el["to"]], key
    print("Frame shapes match all five models")


if __name__ == "__main__":
    for ship in ("brig", "coaster", "drakkar", "fishing_launch", "sailing_sloop_construction"):
        inspect(ship)
    frames()
