"""AndroidManifest.xml is the single release version source."""
import json, re
from pathlib import Path
from xml.etree import ElementTree
manifest=ElementTree.parse(Path(__file__).with_name("AndroidManifest.xml")).getroot()
ns="{http://schemas.android.com/apk/res/android}"
name=manifest.attrib[ns+"versionName"]
code=int(manifest.attrib[ns+"versionCode"])
if not re.fullmatch(r"(0|[1-9]\d*)[.](0|[1-9]\d*)[.](0|[1-9]\d*)(-(beta|rc)[.][1-9]\d*)?",name) or not 0<code<=2100000000:
    raise ValueError("Invalid release version")
tag="v"+name
apk="TS18-Launcher-"+tag+".apk"
release=dict(tag=tag,title="TS18 Launcher "+tag,versionCode=code,prerelease="-" in name,apk=apk)
if __name__=="__main__":
    print(json.dumps(release,indent=2))
