"""Check the full width of ship plaques against local hulls and shields."""
from pathlib import Path
import json
import re
import numpy as np

root = Path(__file__).resolve().parents[1] / 'common/src/main'
source = (root / 'java/com/yab1oko/yblkships/client/SternLettering.java').read_text()
models = {
    'BRIG': ('brig', 0, 1),
    'COASTER': ('coaster', 1.05, 1),
    'LAUNCH': ('fishing_launch', .54, 1),
    'SLOOP': ('sailing_sloop', 0, -1),
    'DINGHY': ('rowing_dinghy', 0, -1),
    'STARBOARD': ('drakkar', .32, 1.5),
    'PORT': ('drakkar', .32, 1.5)
}


def check(label, name, lift, scale):
    values = re.search(label + r' = new Plaque\((.*?)\)', source)[1]
    x, y, z, width, yaw, slope = [float(v.replace('F','')) for v in values.split(',')]
    yaw, slope = np.radians([yaw, slope])
    right = np.array([np.cos(yaw), 0, -np.sin(yaw)])
    up = np.array([np.sin(yaw)*np.sin(slope), np.cos(slope), np.cos(yaw)*np.sin(slope)])
    normal = np.cross(right, up)
    model = json.loads((root / 'resources/assets/yblk_ships/geometry' / (name+'.json')).read_bytes())
    vertices = np.concatenate([m['vertices'] for m in model if m['part'] not in
                               ('yard_frame','port','starboard','left','right','oar_port','oar_starboard')])
    faces = vertices.reshape(-1,4,5)[:,:,:3] * [scale,abs(scale),scale] / 16 + [0,lift,0]
    # Project onto the plaque and interpolate signed depth in the same triangles as the renderer.
    triangles = faces[:,[[0,1,2],[0,2,3]]].reshape(-1,3,3)
    for angle in (0,-30,30):
        local = (triangles-[x,y,z]) @ np.stack([right,up,normal]).T
        local[:,:,0] -= np.tan(np.radians(angle))*local[:,:,2]
        a, b, c = local.transpose(1,0,2)
        u, v = b-a, c-a
        det = u[:,0]*v[:,1]-u[:,1]*v[:,0]
        mask = np.abs(det)>1e-10
        a, u, v, det = a[mask], u[mask], v[mask], det[mask]
        for dx in np.linspace(-width*.49,width*.49,31):
            for dy in (-.078,0,.078):
                p = ((dx-a[:,0])*v[:,1]-(dy-a[:,1])*v[:,0])/det
                q = ((dy-a[:,1])*u[:,0]-(dx-a[:,0])*u[:,1])/det
                depth = a[:,2]+p*u[:,2]+q*v[:,2]
                visible = depth[(p>=0)&(q>=0)&(p+q<=1)]
                assert len(visible) and -.09 < visible.max() < -.005, (label,angle,dx,dy,visible.max(initial=-99))
    print(label, 'clear at 0 and +/-30 degrees')


for key, model in models.items():
    check(key,*model)
