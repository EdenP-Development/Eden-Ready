"""Disposable CI emulator only: real process stop/relaunch with exact saved bytes."""
import os, subprocess, time, re, xml.etree.ElementTree as ET

PACKAGE = "com.edenpractical.ready.debug"
ACTIVITY = PACKAGE + "/com.edenpractical.ready.MainActivity"
SERIAL = os.environ.get("ANDROID_SERIAL", "")
if os.environ.get("EDEN_DISPOSABLE_CI") != "1" or not re.fullmatch(r"emulator-\d+", SERIAL):
    raise SystemExit("Explicit disposable emulator serial required")
def adb(*args):
    return subprocess.check_output(["adb","-s",SERIAL,*args],timeout=30)
def shell(*args):
    return adb("shell",*args).decode().strip()
def node(text):
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        shell("uiautomator","dump","/sdcard/eden-starter-window.xml")
        xml=adb("exec-out","cat","/sdcard/eden-starter-window.xml")
        for n in ET.fromstring(xml).iter("node"):
            if n.get("text")==text: return n
        time.sleep(.25)
    raise RuntimeError("UI text not found: "+text)
def launch():
    shell("am","start","-W","-n",ACTIVITY)
def record():
    return adb("exec-out","run-as",PACKAGE,"cat","files/progress.record")
# connectedDebugAndroidTest can uninstall the app after execution.
# Require an explicitly installed fixture before any destructive action.
if shell("getprop","ro.kernel.qemu") != "1":
    raise SystemExit("Not an emulator")
if not shell("pm","path",PACKAGE).startswith("package:"):
    raise SystemExit("Demo APK not installed")
try:
    if shell("pm","clear",PACKAGE)!="Success": raise RuntimeError("Fixture reset failed")
    launch()
    node("Progress ready.")
    node("Count: 0")
    coords=list(map(int,re.findall(r"\d+",node("Add one").get("bounds",""))))
    if len(coords)!=4: raise RuntimeError("Missing button bounds")
    shell("input","tap",str((coords[0]+coords[2])//2),str((coords[1]+coords[3])//2))
    node("Saved locally.")
    node("Count: 1")
    before=record()
    if before!=b"eden-local\n1\n1": raise RuntimeError("Unexpected saved bytes")
    shell("am","force-stop",PACKAGE)
    # pidof exit 1 means no process. Other errors fail closed.
    stopped=subprocess.run(["adb","-s",SERIAL,"shell","pidof",PACKAGE],capture_output=True,timeout=30)
    if stopped.returncode!=1 or stopped.stdout.strip(): raise RuntimeError("Process stop not verified")
    launch()
    node("Progress ready.")
    node("Count: 1")
    if record()!=before: raise RuntimeError("Record changed on restart")
    print("COLD_RESTART PASS: process stopped, UI count restored, exact record unchanged",flush=True)
finally:
    # Preserve the primary error even if cleanup fails.
    for args in [("am","force-stop",PACKAGE),("pm","clear",PACKAGE),("rm","-f","/sdcard/eden-starter-window.xml")]:
        try:
            shell(*args)
        except (subprocess.SubprocessError, OSError) as exc:
            print(f"Cleanup warning: {exc}",flush=True)
