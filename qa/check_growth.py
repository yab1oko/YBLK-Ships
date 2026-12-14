"""Project each colony centre onto the coat and the actual ship mesh."""
import json
from pathlib import Path
import numpy as np

def read(name):
    file = Path(__file__).resolve().parents[1] / 'common/src/main/resources/assets/yblk_ships/geometry' / (name+'.json')
    return json.loads(file.read_bytes())

def pts(mesh):
    return np.array(mesh['vertices']).reshape(-1,5)

def surface(mesh, y, z, sign):
    tri = mesh[:, [[0,1,2],[0,2,3]], :3].reshape(-1,3,3)
    a, b, c = tri.transpose(1,0,2)
    u, v = b-a, c-a
    det = u[:,1]*v[:,2] - u[:,2]*v[:,1]
    with np.errstate(divide='ignore', invalid='ignore'):
        f = ((y-a[:,1])*v[:,2] - (z-a[:,2])*v[:,1])/det
        h = ((z-a[:,2])*u[:,1] - (y-a[:,1])*u[:,2])/det
        x = (a[:,0] + u[:,0]*f + v[:,0]*h)*sign
        mask = (f>=0) & (h>=0) & (f+h<=1) & (x>0)
    return x[mask].max() if mask.any() else np.nan


models = [
    ('brig', 'brig', 0, 1),
    ('coaster', 'coaster', 1.05, 1),
    ('drakkar', 'drakkar', .32, 1.5),
    ('fishing_launch', 'fishing_launch', .54, 1),
    ('sloop', 'sailing_sloop', 0, 1),
    ('rowboat', 'rowing_dinghy', 0, 1)
]
for name, model, lift, scale in models:
    coat = np.array(read(name+'_coat')).reshape(-1,4,5)
    parts = ('fixed', 'outer_hull', 'fairing', 'paintable_hull', 'hull')
    hull = np.concatenate([pts(m) for m in read(model) if m['part'] in parts]).reshape(-1,4,5)
    hull[:,:,:3] = hull[:,:,:3]*scale/16 + [0,lift,0]
    colonies = np.array(read(name+'_colonies'))
    assert colonies.shape[0] == 6 and colonies.shape[1] >= 336
    sites = colonies[:,:96].reshape(6,6,16)[:,:,:3].mean(1)
    for x, y, z in sites:
        outer = surface(coat,y,z,np.sign(x))
        inner = surface(hull,y,z,np.sign(x))
        assert 0 < outer-inner < .04 and abs(outer-abs(x)) < .75, (name,x,y,z,outer,inner)
    print(name, "6 surface sites OK")
