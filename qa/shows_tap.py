"""Tap-test packaged APKs on a fresh CI emulator, using only synthetic account and catalogue data."""
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import re
import subprocess
import threading
import time
from urllib.parse import urlsplit, parse_qs
import xml.etree.ElementTree as ET

out = Path("proof")
out.mkdir(exist_ok=True)
folders = ["TAMIL TV SHOWS", "TAMIL WEB SERIES", "NETFLIX | TAMIL SERIES",
           "PRIME | TAMIL SERIES", "HOTSTAR | TAMIL SERIES", "AHA | TAMIL SERIES"]
categories = [{"id": str(i + 1), "title": name} for i, name in enumerate(folders)]
shows = {"Singing":"Super Singer Junior", "Dance":"Dance Jodi Dance",
         "Comedy":"KPY Champions", "Reality":"Bigg Boss Tamil", "Cooking":"Cooku With Comali",
         "Talk":"Neeya Naana", "Game":"Start Music", "Kids":"Kids Show"}
requests = []
def fixture(action, q):
    if action == "handshake": return {"token":"emulator-fixture"}
    if action == "get_profile": return {"id":"42"}
    if action == "get_genres": return [{"id":"1", "title":"Tamil TV"}]
    if action == "get_all_channels":
        return [{"id":"1","name":"Sun TV","tv_genre_id":"1","language":"Tamil","cmd":"fixture"}]
    if action == "get_categories": return categories
    if action != "get_ordered_list": return []
    cat, parent, season = (q.get(k,["0"])[0] for k in ("category","movie_id","season_id"))
    requests.append((cat,parent,season))
    if parent == "0":
        titles = list(shows.values()) if cat == "1" else (["Sun Singer"] if cat == "2" else ["Test series "+cat])
        rows = [dict(id=str(int(cat)*100+i), name=title, is_series=1, category_id=cat,
                     genres_str=("Comedy" if title=="Super Singer Junior" else ""), language="Tamil")
                for i,title in enumerate(titles)]
    elif (cat,parent,season)==("1","100","0"):
        rows = [dict(id="801",name="Season 1",season_number=1)]
    elif (cat,parent,season)==("1","100","801"):
        rows = [dict(id="901",name="Episode 1"),dict(id="902",name="Episode 2")]
    else: rows=[]
    return {"data":rows,"total_items":len(rows),"last_page":1}

class LocalOnly(BaseHTTPRequestHandler):
    # This is a closed fixture, with no forwarding or upstream connection.
    def log_message(self, *args): pass
    def do_GET(self):
        u = urlsplit(self.path)
        if u.path != "/fixture":
            self.send_error(404)
            return
        q = parse_qs(u.query)
        action = q.get("action",[""])[0]
        payload = json.dumps({"js":fixture(action,q)}).encode()
        self.send_response(200)
        self.send_header("Content-Type","application/json")
        self.send_header("Content-Length",str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

def adb(*args, data=None):
    return subprocess.check_output(["adb",*args], input=data, timeout=35)
def shell(*args):
    return adb("shell",*args).decode().strip()
def log(message):
    print(message)
    with (out/"results.txt").open("a") as f: print(message,file=f)
def snap(name):
    (out/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
def ui():
    shell("uiautomator","dump","/sdcard/tap.xml")
    xml = adb("exec-out","cat","/sdcard/tap.xml")
    return [v.attrib for v in ET.fromstring(xml).iter("node")]
def labels(nodes):
    return [n[k] for n in nodes for k in ("text","content-desc") if n.get(k)]
def wait_for(label, *, legacy=False, timeout=18):
    until = time.monotonic()+timeout
    last = []
    while time.monotonic()<until:
        time.sleep(.25)
        try: nodes=ui()
        except (ET.ParseError,subprocess.CalledProcessError): continue
        last=labels(nodes)
        if not legacy:
            assert not any("provider categories" in v.lower() or v in folders for v in last), "Folder chooser appeared"
        if label in last: return nodes
    raise AssertionError((label,"Missing from visible UI",last))
def tap(nodes,label):
    choices=[n for n in nodes if n.get("content-desc")==label or n.get("text")==label]
    node=max(choices,key=lambda n: (n["class"]=="android.widget.Button",n["clickable"]=="true"))
    l,t,r,b=map(int,re.findall(r"\d+",node["bounds"]))
    assert r>l and b>t
    shell("input","tap",str((l+r)//2),str((t+b)//2))

def launch(build,package):
    print("Installing",build,adb("install",build+".apk").decode())
    # getPreferences uses the local activity name. The applicationIds differ from its class namespace.
    prefs=b'''<map>
      <string name="portal_url">http://new.gprod.co:18231/fixture</string>
      <string name="portal_mac">02:00:00:00:00:01</string>
      <boolean name="network_notice_accepted" value="true" />
      <boolean name="tiger_intro" value="false" />
    </map>'''
    shell("run-as",package,"mkdir","-p","shared_prefs")
    for name in ("com.jb.streampro.MainActivity","MainActivity"):
        adb("shell","-T","run-as",package,"sh","-c","'cat > shared_prefs/"+name+".xml'",data=prefs)
    print(shell("run-as",package,"ls","-l","shared_prefs"))
    print(shell("am","start","-W","-n",package+"/com.jb.streampro.MainActivity"))
    time.sleep(2)
    tap(wait_for("Shows"),"Shows")
    tiles=wait_for("Singing")
    snap(build+"-shows")
    tap(tiles,"Singing")

def test():
    assert adb("get-serialno").decode().startswith("emulator-")
    shell("wm","size","1080x2340")
    shell("wm","density","440")
    shell("settings","put","system","accelerometer_rotation","0")
    shell("settings","put","system","user_rotation","0")
    # The emulator uses the loopback-only mock for HTTP, and has no external DNS.
    shell("settings","put","global","http_proxy","10.0.2.2:18231")
    time.sleep(2)
    assert "18231" in shell("settings","get","global","http_proxy")
    base="com.jb.streampro.player"
    launch("auto",base+".autosort")
    results=wait_for("Super Singer Junior")
    assert "Sun Singer" in labels(results)
    assert all(t not in labels(results) for k,t in shows.items() if k!="Singing")
    assert all((str(i),"0","0") in requests for i in range(1,7)), requests
    snap("auto-singing")
    log("PASS Auto 0.9.9: bottom Shows tab, then Singing. Two matching titles from two folders, six folders read, no chooser.")
    tap(results,"Super Singer Junior")
    wait_for("Episode 2")
    assert ("1","100","0") in requests and ("1","100","801") in requests
    snap("auto-episodes")
    log("PASS Series, season and episodes opened with the original fixture IDs. No playback requested.")
    shell("input","keyevent","BACK")
    wait_for("Super Singer Junior")
    shell("input","keyevent","BACK")
    tiles=wait_for("Singing")
    log("PASS Back returns to Singing titles and then Shows.")
    for key,title in list(shows.items())[1:]:
        tap(tiles,key)
        result=wait_for(title)
        assert "Super Singer Junior" not in labels(result)
        log("PASS "+key+" opened "+title+" directly.")
        shell("input","keyevent","BACK")
        tiles=wait_for("Singing")
    shell("am","force-stop",base+".autosort")
    launch("player",base)
    old=wait_for("Singing • provider categories",legacy=True)
    snap("player-popup")
    assert all(f in labels(old) for f in folders)
    log("REPRODUCED Player 0.9.1: Singing • provider categories with the same six folders.")

if __name__=="__main__":
    server=ThreadingHTTPServer(("127.0.0.1",18231),LocalOnly)
    threading.Thread(target=server.serve_forever,daemon=True).start()
    try: test()
    except Exception:
        print("Fixture catalogue requests",requests)
        snap("failure")
        raise
    finally: server.shutdown()
