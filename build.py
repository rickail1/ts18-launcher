"""Build in a temporary source snapshot. Requires Windows, Python, JDK and Android SDK."""
from pathlib import Path
import os, sys, subprocess, tempfile, shutil, hashlib
root=Path(__file__).resolve().parent
os.chdir(root)
sys.path.insert(0,str(root/'work/desk'))
from version import tag
def run(*args):
    subprocess.run(args,cwd=stage,check=True)
if sys.argv[1:] not in ([],['test']):
    raise SystemExit("python build.py [test]")
with tempfile.TemporaryDirectory() as tmp:
    stage=Path(tmp)
    for folder in ['work/desk','work/maps','work/probe','tests']:
        shutil.copytree(root/folder,stage/folder,ignore=shutil.ignore_patterns('__pycache__'))
    shutil.copyfile('work/build_android.py',stage/'work/build_android.py')
    (stage/'outputs').mkdir()
    shutil.copyfile('outputs/TS18-Record.html',stage/'outputs/TS18-Record.html')
    (stage/'work/classes/tests').mkdir(parents=True)
    run(sys.executable,'tests/check_radio.py')
    run('javac','-encoding','UTF-8','--release','11','-d','work/classes/tests','work/desk/SpeedLimits.java','work/desk/LimitBuilder.java','work/desk/MapTransfer.java','work/probe/CloudCaption.java','tests/CheckLimits.java','tests/BuildLimits.java','tests/TransferTest.java','tests/MediaTest.java')
    for name in ['local.ts18.desk.TransferTest','MediaTest']:
        run('java','-ea','-cp','work/classes/tests',name)
    samples=subprocess.check_output(['java','-ea','-cp','work/classes/tests','local.ts18.desk.CheckLimits'],cwd=stage)
    if samples.strip()!=(stage/'work/maps/limit-samples.json').read_bytes().strip():
        raise SystemExit('Limit replay mismatch')
    print('PASS 65 speed samples')
    if len(sys.argv)==1:
        os.environ['TS18_LOCAL_KEYS']=str(root/'.local')
        for name in ['build','preview','integration']:
            run(sys.executable,'-X','utf8','work/desk/'+name+'.py')
        out=root/'dist'
        out.mkdir(exist_ok=True)
        target=out/('TS18-Launcher-'+tag+'-debug.apk')
        shutil.copyfile(stage/'outputs/TS18-Desk.apk',target)
        shutil.copyfile(stage/'outputs/TS18-Adelaide.html',out/'preview.html')
        shutil.copyfile(stage/'work/classes/replay.html',out/'replay.html')
        print(target,hashlib.sha256(target.read_bytes()).hexdigest())
