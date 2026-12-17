from pathlib import Path
import subprocess as sp, os, zipfile, shutil
root=Path(__file__).resolve().parents[1]
os.chdir(root)
jdk=Path(os.environ['JAVA_HOME'])/'bin' if os.getenv('JAVA_HOME') else Path(shutil.which('javac') or 'javac').resolve().parent
sdk=Path(os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT') or 'sdk')
bt=Path(os.getenv('TS18_TOOLS') or sdk/'build-tools'/'36.0.0')
lib=os.getenv('ANDROID_JAR') or str(sdk/'platforms/android-29/android.jar')
keydir=Path(os.environ['TS18_LOCAL_KEYS'])
keydir.mkdir(exist_ok=True)
if not (keydir/'debug.p12').exists():
 run_key=[jdk/'keytool.exe','-genkeypair','-storetype','PKCS12','-keystore',keydir/'debug.p12','-alias','ts18-debug','-storepass','android','-keypass','android','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=TS18 local debug']
 sp.run(run_key,check=True)
def run(*args): sp.run(args,check=True)
def sign(*args): run(jdk/'java.exe','-jar',bt/'lib/apksigner.jar',*args)
def build(module, name, sources, page=None):
 desk=Path('work')/module
 t=Path('work/classes')/(module+'-release')
 t.mkdir(parents=True,exist_ok=True)
 if any(t.iterdir()):raise SystemExit('Use python build.py in the repository root')
 jars=sorted(Path('work/maps').glob('*.jar')) if module=='desk' else []
 cp=os.pathsep.join([lib]+list(map(str,jars)))
 run(jdk/'javac.exe','--release','11','-encoding','UTF-8','-cp',cp,'-d',t,*sources)
 run(jdk/'jar.exe','cf',t/'app.jar','-C',t,'local')
 run(jdk/'java.exe','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--lib',lib,'--min-api','29','--output',t,t/'app.jar',*jars)
 resources=[]
 if (desk/'res').is_dir():
  run(bt/'aapt2.exe','compile','--dir',desk/'res','-o',t/'resources.zip')
  resources=[t/'resources.zip']
 run(bt/'aapt2.exe','link','-I',lib,'--manifest',desk/'AndroidManifest.xml','-o',t/'base.apk',*resources)
 with zipfile.ZipFile(t/'base.apk','a') as z:
  for dex in t.glob('classes*.dex'): z.write(dex,dex.name)
  if page:
   z.writestr('assets/index.html',page.encode())
   for item in ['COPYING','COPYING.LESSER','README.md','NOTICE-app.txt']:
    z.write(Path('work/maps')/item,'assets/'+item,compress_type=zipfile.ZIP_DEFLATED)
 run(bt/'zipalign.exe','-f','4',t/'base.apk',t/'aligned.apk')
 sign('sign','--ks',str(keydir/'debug.p12'),'--ks-pass','pass:android','--out',t/'signed.apk',t/'aligned.apk')
 sign('verify','--verbose',t/'signed.apk')
 shutil.copyfile(t/'signed.apk',Path('outputs')/(name+'.apk'))
