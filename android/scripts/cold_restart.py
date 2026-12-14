"""Synthetic workspace cold restart; dedicated disposable debug emulator only."""
import os, subprocess, time, re, xml.etree.ElementTree as ET, base64, uuid
PACKAGE="com.edenpractical.ready.debug"
ACTIVITY=PACKAGE+"/com.edenpractical.ready.MainActivity"
SERIAL=os.environ.get("ANDROID_SERIAL","")
XML="/sdcard/eden-ready-window.xml"
if os.environ.get("EDEN_DISPOSABLE_CI")!="1" or not re.fullmatch(r"emulator-\d+",SERIAL):
    raise SystemExit("Explicit disposable emulator required")
def adb(*args):
    return subprocess.check_output(["adb","-s",SERIAL,*args],timeout=40)
def shell(*args):
    return adb("shell",*args).decode().strip()
def node(text, scroll=False):
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        shell("uiautomator","dump",XML)
        for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node"):
            if n.get("text")==text or n.get("content-desc")==text: return n
        if scroll:
            dims=shell("wm","size")
            w,h=map(int,re.findall(r"(\d+)x(\d+)",dims)[-1])
            shell("input","swipe",str(w//2),str(h*3//4),str(w//2),str(h//3),"400")
        time.sleep(.4)
    raise RuntimeError("UI text not found: "+text)
def tap_node(text, scroll=False):
    n=node(text,scroll)
    bounds=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    assert len(bounds)==4
    shell("input","tap",str((bounds[0]+bounds[2])//2),str((bounds[1]+bounds[3])//2))
def map_record():
    return adb("exec-out","run-as",PACKAGE,"cat","files/maps.record")
def plan_record():
    return adb("exec-out","run-as",PACKAGE,"cat","files/plans.record")
def launch():
    shell("am","start","-W","-n",ACTIVITY)
def record():
    return adb("exec-out","run-as",PACKAGE,"cat","files/workspaces.record")
def stop():
    shell("am","force-stop",PACKAGE)
    p=subprocess.run(["adb","-s",SERIAL,"shell","pidof",PACKAGE],capture_output=True,timeout=30)
    if p.returncode!=1 or p.stdout.strip(): raise RuntimeError("Process stop not verified")
if shell("getprop","ro.kernel.qemu")!="1" or not shell("pm","path",PACKAGE).startswith("package:"):
    raise SystemExit("Installed disposable debug emulator fixture required")
# Seed via run-as to isolate process reopening from separate UI-create acceptance.
# No clear/uninstall; refuse to replace any existing workspace file.
wid=str(uuid.UUID("91b98d01-0782-40b2-a738-2a38e4691552"))
label=base64.urlsafe_b64encode(b"Synthetic Restart").decode().rstrip("=")
expected=f"eden-local\n1\n{wid}\n{wid}|RESIDENCE|{label}".encode()
stop()
for suffix in ("",".bak",".new"):
    result=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e","files/workspaces.record"+suffix],capture_output=True,timeout=30)
    if result.returncode!=1 or result.stderr.strip(): raise RuntimeError("Existing record or unavailable fixture; refusing overwrite")
# Dedicated fresh installation only. noclobber adds a second overwrite guard.
cmd="umask 077; mkdir -p files; set -C; cat > files/workspaces.record"
subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"sh","-c","'"+cmd+"'"],input=expected,check=True,timeout=30)
try:
    assert record()==expected
    launch()
    node("Workspaces ready")
    node("Synthetic Restart · Residence · Selected")
    stop()
    launch()
    node("Workspaces ready")
    node("Synthetic Restart · Residence · Selected")
    assert record()==expected
    # UI-create a real map through the production save path.
    for suffix in ("",".bak",".new"):
        result=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e","files/maps.record"+suffix],capture_output=True,timeout=30)
        if result.returncode!=1 or result.stderr.strip(): raise RuntimeError("Existing map record; refusing fixture")
    tap_node("Maps")
    tap_node("New map name",scroll=True)
    shell("input","text","RestartMap")
    shell("input","keyevent","4")
    tap_node("Create map",scroll=True)
    # The save status is above the editor; poll the actual record instead.
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        try:
            if map_record().startswith(b"eden-local\n1\nmaps-v1\n"): break
        except subprocess.CalledProcessError: pass
        time.sleep(.25)
    saved=map_record()
    assert saved.startswith(b"eden-local\n1\nmaps-v1\n")
    assert wid.encode() in saved
    assert base64.urlsafe_b64encode(b"RestartMap").rstrip(b"=") in saved
    tap_node("Place exit",scroll=True)
    canvas=node("Map RestartMap, 0 elements.",scroll=True)
    x1,y1,x2,y2=map(int,re.findall(r"\d+",canvas.get("bounds","")))
    assert x2>x1 and y2>y1
    shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        saved=map_record()
        if b"|EXIT|" in saved: break
        time.sleep(.25)
    assert b"|EXIT|" in saved
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Maps")
    node("RestartMap · Selected map")
    node("Map RestartMap, 1 elements.",scroll=True)
    assert map_record()==saved
    assert record()==expected
    # Create and edit a real plan using the same installed application.
    for suffix in ("",".bak",".new"):
        result=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e","files/plans.record"+suffix],capture_output=True,timeout=30)
        if result.returncode!=1 or result.stderr.strip(): raise RuntimeError("Existing plan record; refusing fixture")
    # Restart first to reset scroll position without clearing any records.
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Plans")
    tap_node("New plan title",scroll=True)
    shell("input","text","RestartPlan")
    shell("input","keyevent","4")
    tap_node("Create plan",scroll=True)
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        try:
            if plan_record().startswith(b"eden-local\n1\nplans-v1\n"): break
        except subprocess.CalledProcessError: pass
        time.sleep(.25)
    assert plan_record().startswith(b"eden-local\n1\nplans-v1\n")
    tap_node("Hazard or situation",scroll=True)
    shell("input","text","SyntheticWeather")
    shell("input","keyevent","4")
    tap_node("Save plan details",scroll=True)
    deadline=time.monotonic()+25
    hazard=base64.urlsafe_b64encode(b"SyntheticWeather").rstrip(b"=")
    while time.monotonic()<deadline:
        saved_plan=plan_record()
        if hazard in saved_plan: break
        time.sleep(.25)
    assert saved_plan.startswith(b"eden-local\n1\nplans-v1\n")
    assert wid.encode() in saved_plan
    assert base64.urlsafe_b64encode(b"RestartPlan").rstrip(b"=") in saved_plan
    assert hazard in saved_plan
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Plans")
    node("RestartPlan · Selected plan")
    node("SyntheticWeather",scroll=True)
    assert plan_record()==saved_plan
    assert map_record()==saved
    assert record()==expected
    print("PLAN_COLD_RESTART PASS: UI-created and edited plan reopened after real process stop; exact plan, map and workspace bytes retained",flush=True)
    print("MAP_COLD_RESTART PASS: UI-created map with exit geometry reopened after real process stop; exact bytes retained",flush=True)
    print("COLD_RESTART PASS: seeded synthetic workspace reopened after real process stop; exact bytes retained",flush=True)
finally:
    shell("am","force-stop",PACKAGE)
    shell("rm","-f",XML)
