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
def node(text):
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        shell("uiautomator","dump",XML)
        for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node"):
            if n.get("text")==text: return n
        time.sleep(.4)
    raise RuntimeError("UI text not found: "+text)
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
    print("COLD_RESTART PASS: seeded synthetic workspace reopened after real process stop; exact bytes retained",flush=True)
finally:
    shell("am","force-stop",PACKAGE)
    shell("rm","-f",XML)
