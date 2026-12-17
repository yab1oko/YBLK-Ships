import subprocess,os,shutil,json,zipfile,sys
from pathlib import Path
root=Path(__file__).resolve().parent
home=Path.home()
cache=home/'.gradle/caches/modules-2/files-2.1'
loom=home/'.gradle/caches/fabric-loom/1.20.1'
mc=Path('D:/Curseforge/Install')
java=home/'.gradle/jdks/eclipse_adoptium-17-amd64-windows.2/bin'
def lib(group,name,v):
 return next((cache/group/name/v).glob(f'*/{name}-{v}.jar'))
loader=lib('net.fabricmc','fabric-loader','0.16.9')
api=lib('net.fabricmc.fabric-api','fabric-api','0.92.2+1.20.1')
cp=[loader,lib('net.fabricmc','sponge-mixin','0.15.4+mixin.0.8.7'),next((cache/'net.fabricmc/intermediary/1.20.1').glob('*/*.jar'))]
cp += [lib('org.ow2.asm',a,'9.9.1') for a in ['asm','asm-tree','asm-analysis','asm-util','asm-commons']]
info=json.loads((mc/'versions/1.20.1/1.20.1.json').read_bytes())
for l in info['libraries']:
 if 'natives-' in l['name'] and not l['name'].endswith('natives-windows'):continue
 p=mc/'libraries'/l['downloads']['artifact']['path']
 if p.is_file() and 'org.ow2.asm' not in l['name']:cp.append(p)
def launch(mode):
 d=root/mode;mods=d/'mods';mods.mkdir(parents=True,exist_ok=True)
 version=json.loads((root.parent/'fabric/src/main/resources/fabric.mod.json').read_bytes())['version']
 filename=f'yblk_ships-fabric-1.20.1-{version}.jar'
 current=Path(os.environ['YBLK_QA_JAR']) if 'YBLK_QA_JAR' in os.environ else root.parent/'release'/filename
 for previous in mods.glob('yblk_ships-fabric-*.jar'):
  if previous.name!=current.name:
   archive=d/'previous';archive.mkdir(exist_ok=True)
   if (archive/previous.name).exists():raise FileExistsError(archive/previous.name)
   previous.rename(archive/previous.name)
 for p in [api,current]:shutil.copy2(p,mods/p.name)
 client=mode=='client'
 args=[str(java/'java.exe'),'-XX:ActiveProcessorCount=4','-Xmx1800M',f'-Djava.io.tmpdir={root}/tmp','-Dfabric.log.level=info']
 if mode=='tests':args+=['-Dfabric-api.gametest','-Dfabric-api.gametest.report-file=tests.xml']
 args+=['-cp',os.pathsep.join(map(str,cp+[loom/('minecraft-client.jar' if client else 'minecraft-extracted_server.jar')])), 'net.fabricmc.loader.impl.launch.knot.Knot'+('Client' if client else 'Server')]
 if client:
  args+=['--username','ShipBuilder','--accessToken','0','--version','1.20.1','--gameDir',str(d),'--assetsDir',str(mc/'assets'),'--assetIndex','5','--quickPlaySingleplayer','AnchorQA','--width','990','--height','650']
  (d/'options.txt').write_text('renderDistance:5\nsimulationDistance:5\npauseOnLostFocus:false\nskipMultiplayerWarning:true\nonboardAccessibility:false\nsoundCategory_master:0.0\n')
 else:
  args+=['nogui']
  (d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26695\nonline-mode=false\nview-distance=4\nsimulation-distance=4\nlevel-type=minecraft:flat\ngenerate-structures=false\nspawn-protection=0\n')
 return subprocess.Popen(args,cwd=d,stdin=subprocess.PIPE,stdout=(d/'run.log').open('w'),stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
if __name__=='__main__':sys.exit(launch(sys.argv[1]).wait())

