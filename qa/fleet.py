"""Run the same Fabric fleet camera in a fresh disposable QA instance per jar."""
import os
from pathlib import Path
import shutil
from statistics import mean
import subprocess
import sys
import tempfile

qa = Path(__file__).resolve().parent


def scenario(fleet="drakkar"):
    lines = (qa / "photos.txt").read_text().splitlines()[:8]
    lines += ["tp @a 0 222 -39 0 24", "wait 3000"]
    if fleet!="drakkar":
        lines.append("forceload add -50 -42 50 50")
        for x in (-48,-24,0,24):
            lines.append(f"fill {x} 197 -40 {x+23} 200 47 minecraft:water")
        lines+=["tp @a 0 236 -65 0 26","wait 2800"]
    for i in range(50):
        kind = (["raider_brig","raider_sloop"][i%2] if fleet=="raider" else
                ["brig","coaster","fishing_launch","sailing_sloop","rowing_dinghy","drakkar"][i%6]
                if fleet=="mixed" else "drakkar")
        x,z = ((i%10*10-45, i//10*16-27) if fleet!="drakkar" else (i%10*5-23,i//10*10-19))
        lines.append(f"summon yblk_ships:{kind} {x} 201 {z} {{BuildStage:7,ShipyardStage:99,ShipyardFormat:2}}")
        if i in (0, 9, 19, 49):
            lines += ["wait 3500", "sample"]
    lines += ["shot fleet", "wait 900", ("tp @a 0 222 -39 180 -25" if fleet=="drakkar" else "tp @a 0 236 -65 180 -25"), "wait 2500", "sample", "quit"]
    return "\n".join(lines)


def report(log):
    samples = [list(map(float,line.split("BENCH ")[1].split()))
               for line in log.read_text(errors="replace").splitlines() if "BENCH " in line]
    if len(samples) != 30:
        raise RuntimeError(f"Expected 30 measurements in {log}, found {len(samples)}")
    print("ships  FPS  sampled_frame_ms  MSPT  heap_MiB  GC_ms")
    for i, count in enumerate([1, 10, 20, 50, "away"]):
        fps, frame, mspt, heap, gc = zip(*samples[6*i:6*i+6])
        print(count, round(mean(fps),1), round(mean(frame)/1e6,2),
              round(mean(mspt),2), round(mean(heap)), int(gc[-1]-gc[0]))


def run(jar,fleet="drakkar"):
    (qa / "tmp").mkdir(exist_ok=True)
    folder = Path(tempfile.mkdtemp(dir=qa / "tmp", prefix=f"fleet-{fleet}-"))
    print(folder, flush=True)
    for name in ("Probe.java", "start.py", "client.py"):
        shutil.copy2(qa / name, folder / name)
    (folder / "tmp").mkdir()
    (folder / "client").mkdir()
    (folder / "client/actions").write_text(scenario(fleet))
    subprocess.run([sys.executable, folder / "client.py"], check=True,
                   env=dict(os.environ, YBLK_QA_JAR=str(jar.resolve(strict=True))))
    log=folder / "client/run.log"
    spawned=sum("[Server thread/INFO]: Summoned new " in line for line in log.read_text(errors="replace").splitlines())
    if spawned!=50: raise RuntimeError(f"Expected 50 summons, got {spawned}")
    report(log)


if __name__ == "__main__":
    import argparse
    parser=argparse.ArgumentParser()
    parser.add_argument("--fleet",choices=("drakkar","mixed","raider"),default="drakkar")
    parser.add_argument("jar",type=Path,nargs="+")
    args=parser.parse_args()
    for jar in args.jar:
        run(jar,args.fleet)
