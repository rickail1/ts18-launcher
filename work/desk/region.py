"""Generate the optional online source. Local maps use the Android file picker."""
import json, re
from pathlib import Path

def require(ok, field):
    if not ok:
        raise ValueError("Invalid region.json: "+field)

def point(p):
    require(len(p)==2 and all(type(v) in (int,float) for v in p)
            and -85<=p[0]<=85 and -180<=p[1]<=180, "lat, lon")
    return p

def bounds(b):
    s,n,w,e=b
    point([s,w])
    point([n,e])
    # The signed 31-bit grid hash repeats after 32768 longitude cells.
    require(s<n and w<e and e-w<163, "south, north, west, east")
    return b

def prepare():
    cfg=json.loads(Path("work/desk/region.json").read_text(encoding="utf-8-sig"))
    ident=cfg["id"]
    require(re.fullmatch("[a-z][a-z0-9-]{0,39}",ident),"id")
    lat,lon=point(cfg["center"])
    d=cfg.get("download",{})
    rows=d.get("regions",[])
    url=d.get("map","")
    base=d.get("base","")
    if d:
        require(url.startswith("https://") and base.startswith("https://") and base.endswith("/") and rows,"download")
    require(len({r[0] for r in rows})==len(rows),"duplicate region")
    for name,label,b in rows:
        require(re.fullmatch("[a-z0-9-]+",name),"region name")
        bounds(b)
    out=Path("work/classes/region")
    out.mkdir(parents=True,exist_ok=True)
    storage=cfg.get("storage",ident)
    require(storage in ("",ident),"storage")
    fields=dict(STORAGE=storage,ID=ident,URL=url,BASE=base,
                NAME=d.get("mapName",ident),LIMIT=d.get("limitName","限速"))
    lines=["package local.ts18.desk;","final class Region {"]
    for k,v in fields.items():
        require(isinstance(v,str),k)
        lines.append(f" static final String {k}={json.dumps(v,ensure_ascii=False)};")
    def array(kind,key,values):
        def literal(v):
            if isinstance(v,list):
                return "{"+",".join(map(literal,v))+"}"
            return json.dumps(v,ensure_ascii=False)
        lines.append(f" static final {kind} {key}={literal(values)};")
    array("double[]","CENTER",[lat,lon])
    array("double[][]","SAMPLES",[point(p) for p in d.get("samples",[])])
    array("String[]","IDS",[r[0] for r in rows])
    array("String[]","LABELS",[r[1] for r in rows])
    array("double[][]","BOUNDS",[r[2] for r in rows])
    java=out/"Region.java"
    java.write_text("\n".join(lines+["}"]),encoding="utf8")
    return java
