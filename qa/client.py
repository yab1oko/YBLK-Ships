from start import *
import gzip,struct
d=root/'client'
(d/'mods').mkdir(parents=True,exist_ok=True)
subprocess.run([java/'javac.exe','-cp',loader,root/'Probe.java'],check=True)
with zipfile.ZipFile(d/'mods/probe.jar','w') as z:
 z.write(root/'Probe.class','Probe.class')
 z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='anchorprobe',version='1.0',environment='client',entrypoints={'client':['Probe']})))
world=d/'saves/AnchorQA'
world.mkdir(parents=True,exist_ok=True)
def string(t):
 b=t.encode();return struct.pack('>H',len(b))+b
def compound(values):
 out=b''
 for name,v in values.items():
  if type(v)==str:n,data=8,string(v)
  elif type(v)==dict:n,data=10,compound(v)
  elif type(v)==bool:n,data=1,bytes([v])
  else:n,data=3,struct.pack('>i',v)
  out+=bytes([n])+string(name)+data
 return out+b'\0'
data=dict(DataVersion=3465,LevelName='AnchorQA',GameType=3,allowCommands=True,initialized=True,SpawnX=0,SpawnY=130,SpawnZ=0,Version=dict(Name='1.20.1',Id=3465,Snapshot=False,Series='main'))
data['WorldGenSettings']=dict(seed=123,generate_features=False,dimensions={'minecraft:overworld':dict(type='minecraft:overworld',generator=dict(type='minecraft:noise',settings='minecraft:overworld',biome_source=dict(type='minecraft:multi_noise',preset='minecraft:overworld')))})
dims=data['WorldGenSettings']['dimensions']
dims['minecraft:the_nether']=dict(type='minecraft:the_nether',generator=dict(type='minecraft:noise',settings='minecraft:nether',biome_source=dict(type='minecraft:multi_noise',preset='minecraft:nether')))
dims['minecraft:the_end']=dict(type='minecraft:the_end',generator=dict(type='minecraft:noise',settings='minecraft:end',biome_source=dict(type='minecraft:the_end')))
data['DragonFight']={}
(world/'level.dat').write_bytes(gzip.compress(b'\x0a\x00\x00'+compound({'Data':data})))
sys.exit(launch('client').wait())

