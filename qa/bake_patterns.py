"""Bake visible side faces and export 1 model unit/texel SVG guides.
Run after geometry edits with Python 3, numpy and shapely 2.1.
"""
from pathlib import Path
import json
import numpy as np
import shapely as sh

root = Path(__file__).resolve().parents[1]
assets = root / 'common/src/main/resources/assets/yblk_ships/geometry'
guides = root / 'qa/hull_patterns'
# Width, height of one side, Z at left edge, Y at top edge
layouts = {
    'brig': (352, 100, -158, 70),
    'raider_brig': (352, 100, -158, 70),
    'coaster': (224, 40, -94, 22),
    'drakkar': (108, 26, -54, 24),
    'fishing_launch': (80, 40, -39, 30),
    'sailing_sloop': (144, 32, -72, 32),
    'rowing_dinghy': (52, 16, -28, 13),
}


def hull(s, m):
    if s in ('brig', 'raider_brig'):
        return m['part'] == 'fixed' and m['stage'] in (0, 1, 7, 12, 13, 14, 15)
    if s == 'drakkar':
        return m['part'] == 'fixed' and m['stage'] == 0
    return m['part'] in ('outer_hull', 'paintable_hull', 'fairing') or (
        m['part'] == 'hull' and m['texture'].endswith('/soft.png'))


def visible(meshes, name):
    # Cast parallel rays through both sides. Keep partially visible planks,
    # but skip hidden backs, decks, internal partitions and edge-on faces.
    faces = []
    for index, mesh in enumerate(meshes):
        if not hull(name, mesh):
            continue
        for number, v in enumerate(np.array(mesh['vertices']).reshape(-1, 4, 5)[:, :, :3]):
            n = np.cross(v[1] - v[0], v[2] - v[0])
            if abs(n[0]) < max(1e-7, .45 * np.linalg.norm(n)):
                continue
            side = 1 if v[:, 0].mean() >= 0 else -1
            faces.append((index, (number + 1) * side, v))
    for side in (-1, 1):
        group = [f for f in faces if f[1] * side > 0]
        triangles = np.array([v[t] for _, _, v in group for t in ([0, 1, 2], [0, 2, 3])])
        polygons = sh.polygons(triangles[:, :, 1:])
        tree = sh.STRtree(polygons)
        normals = np.cross(triangles[:, 1] - triangles[:, 0], triangles[:, 2] - triangles[:, 0])
        for index, number, v in group:
            for t in ([0, 1, 2], [0, 2, 3]):
                tri = v[t]
                if sh.Polygon(tri[:, 1:]).area < 1e-7:
                    continue
                center = tri.mean(axis=0)
                samples = np.vstack((center, tri * .94 + center * .06))
                rays, hits = tree.query(sh.points(samples[:, 1:]), predicate='within')
                delta = triangles[hits, 0] - samples[rays]
                depth = (delta * normals[hits]).sum(axis=1) / normals[hits, 0]
                if len(set(rays[side * depth > .01])) < len(samples):
                    yield index, number, v
                    break


def bake(name, layout):
    path = assets / (name + '.json')
    meshes = json.loads(path.read_bytes())
    for mesh in meshes:
        mesh.pop('pattern', None)
    w, h, left, top = layout
    paths = []
    for i, face, v in visible(meshes, name):
        pattern = meshes[i].setdefault('pattern', dict(name=name, width=w, height=h, left=left, top=top, faces=[]))
        pattern['faces'].append(face)
        x = v[:, 2] - left
        if face < 0:
            x = w - x
        y = top - v[:, 1]
        assert min(x) >= 1 and max(x) <= w-1 and min(y) >= 1 and max(y) <= h-1, (name, i, face)
        points = ' '.join(f'{a:.3f},{b:.3f}' for a, b in zip(x, y + (h if face < 0 else 0)))
        paths.append(f'<polygon points="{points}"/>')
    assert paths
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{2*h}" viewBox="0 0 {w} {2*h}">',
           '<g id="UV" fill="#abdad4" stroke="#28515b" stroke-width=".14">', *paths,
           '</g>', '<g id="Paint"/>', '</svg>']
    guides.mkdir(exist_ok=True)
    (guides / (name + '.svg')).write_text('\n'.join(svg), encoding='utf8', newline='\n')
    path.write_text(json.dumps(meshes, separators=(',', ':')), encoding='utf8')
    print(name, len(paths), 'pattern faces')


if __name__ == '__main__':
    for name, layout in layouts.items():
        bake(name, layout)
