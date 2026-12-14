"""Check static ship meshes and the resource-pack layout. Requires numpy and shapely 2.1."""
from pathlib import Path
from collections import defaultdict
import json
import struct
import zipfile
import numpy as np
import shapely as sh
from bake_patterns import layouts, visible

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'common/src/main/resources/assets/yblk_ships/geometry'
GUIDES = ROOT / 'qa/hull_patterns'


def planes(meshes):
    groups = defaultdict(list)
    for mi, mesh in enumerate(meshes):
        vertices = np.array(mesh['vertices']).reshape(-1, 4, 5)
        assert len(vertices) and np.isfinite(vertices).all(), mesh['part']
        for fi, quad in enumerate(vertices):
            xyz = quad[:, :3]
            normal = np.cross(xyz[1] - xyz[0], xyz[2] - xyz[0])
            if np.linalg.norm(normal) < 1e-7:
                continue
            axis = np.argmax(abs(normal))
            normal /= normal[axis]
            if abs((xyz[3] - xyz[0]) @ normal) > 1e-4:
                continue
            key = (*np.round(normal, 5), round(normal @ xyz[0], 4))
            polygon = sh.Polygon(np.delete(xyz, axis, axis=1))
            if polygon.is_valid and polygon.area > 1e-6:
                groups[key].append((polygon, mi, fi))
    for key, items in groups.items():
        if len(items) < 2:
            continue
        polygons = [t[0] for t in items]
        for i, j in sh.STRtree(polygons).query(polygons).T:
            if i >= j:
                continue
            p, mi, fi = items[i]
            q, mj, fj = items[j]
            if p.intersection(q).area > .0001:
                yield key, mi, fi, mj, fj, p, q


def conflicts(meshes):
    for pair in planes(meshes):
        _, i, _, j, _, _, _ = pair
        x, y = meshes[i]['part'], meshes[j]['part']
        # These placeholders are skipped at render time. Oars have independent transforms.
        if x.startswith('gun') or y.startswith('gun') or {x, y} == {'port', 'starboard'}:
            continue
        yield pair


def check_pattern(name, meshes, pack):
    width, height, left, top = layouts[name]
    png = pack.read(f'assets/yblk_ships/textures/entity/hull_patterns/{name}.png')
    assert struct.unpack('>II', png[16:24]) == (width, height * 2), name
    expected = defaultdict(list)
    for i, face, points in visible(meshes, name):
        expected[i].append(face)
        assert np.all((points[:, 2] > left) & (points[:, 2] < left + width))
        assert np.all((points[:, 1] < top) & (points[:, 1] > top - height))
    assert expected and any(f < 0 for group in expected.values() for f in group)
    assert any(f > 0 for group in expected.values() for f in group)
    for i, mesh in enumerate(meshes):
        wanted = dict(name=name, width=width, height=height, left=left, top=top,
                      faces=expected[i]) if i in expected else None
        assert mesh.get('pattern') == wanted, (name, i, 'regenerate with qa/bake_patterns.py')


if __name__ == '__main__':
    with zipfile.ZipFile(GUIDES / 'YBLK-Compass.zip') as pack:
        assert pack.testzip() is None and json.loads(pack.read('pack.mcmeta'))['pack']['pack_format'] == 15
        for name in [*layouts, 'sailing_sloop_construction', 'windlass']:
            meshes = json.loads((ASSETS / (name + '.json')).read_bytes())
            pairs = list(conflicts(meshes))
            assert not pairs, (name, len(pairs), pairs[:2])
            if name in layouts:
                check_pattern(name, meshes, pack)
            print(name, 'OK')
