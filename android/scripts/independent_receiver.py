"""Synthetic workspace cold restart; dedicated disposable debug emulator only."""
import os, subprocess, time, re, xml.etree.ElementTree as ET, base64, uuid
def connectivity_isolated(state, dump):
    # Require explicit confirmed radio settings, no active default network,
    # and an empty current network-agent section; fail closed on unknown formats.
    no_default=bool(re.search(r"(?m)^[ \t]*Active default network:[ \t]*none[ \t]*$",dump,re.I))
    agents=re.search(r"(?ms)^[ \t]*Current Networks:[ \t]*\n(.*?)(?=^[ \t]*(?:Status for known UIDs:|Network Requests:))",dump)
    return state[:2]==("1","0") and no_default and agents is not None and not agents.group(1).strip()

def verify_isolation_parser():
    isolated=("1","0","1") # Mobile preference may remain on in airplane mode.
    observed="Active default network: none\nCurrent Networks:\n\nStatus for known UIDs:\nNetwork Requests:\n  INTERNET"
    assert connectivity_isolated(isolated,observed)
    assert not connectivity_isolated(("0","0","0"),observed)
    assert not connectivity_isolated(("1","1","0"),observed)
    assert not connectivity_isolated(isolated,observed.replace("network: none","network: 100"))
    assert not connectivity_isolated(isolated,observed.replace("Current Networks:\n","Current Networks:\n  NetworkAgentInfo WIFI INTERNET\n"))
    assert not connectivity_isolated(isolated,observed.replace("Current Networks:\n","Current Networks:\n  unknown agent\n"))
    assert not connectivity_isolated(isolated,observed.replace("Current Networks:","Unknown Networks:"))
    assert not connectivity_isolated(isolated,observed.split("Status for known UIDs:")[0])
    print("RECEIVER_ISOLATION_PARSER PASS: eight positive/negative cases",flush=True)

verify_isolation_parser()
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
    print("UI_DIAGNOSTIC:",text,[(n.get("package"),n.get("text"),n.get("content-desc")) for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node") if n.get("text") or n.get("content-desc")],flush=True)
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
def location_record():
    return adb("exec-out","run-as",PACKAGE,"cat","files/locations.record")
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
# Separate fresh CI emulator; only synthetic ciphertext crosses the job boundary.
from pathlib import Path
import hashlib
def picker_nodes():
    shell("uiautomator","dump",XML)
    return list(ET.fromstring(adb("exec-out","cat",XML)).iter("node"))
def enter_secret(index,value,expected_count):
    fields=[n for n in picker_nodes() if n.get("class")=="android.widget.EditText"]
    assert len(fields)==expected_count, "Password field count mismatch"
    bounds=list(map(int,re.findall(r"\d+",fields[index].get("bounds",""))))
    assert len(bounds)==4 and bounds[2]>bounds[0] and bounds[3]>bounds[1]
    shell("input","tap",str((bounds[0]+bounds[2])//2),str((bounds[1]+bounds[3])//2))
    deadline=time.monotonic()+10
    while time.monotonic()<deadline:
        fields=[n for n in picker_nodes() if n.get("class")=="android.widget.EditText"]
        if len(fields)==expected_count and fields[index].get("focused")=="true": break
        time.sleep(.25)
    else:
        raise RuntimeError("Password field focus not established")
    shell("input","text",value)
    shell("input","keyevent","4")
    fields=[n for n in picker_nodes() if n.get("class")=="android.widget.EditText"]
    assert len(fields)==expected_count
    assert fields[index].get("text","").count("•")==len(value), "Masked input length mismatch"

def top():
    w,h=map(int,re.findall(r"(\d+)x(\d+)",shell("wm","size"))[-1])
    for _ in range(8):
        shell("input","swipe",str(w//12),str(h//3),str(w//12),str(h*3//4),"350")
def snapshot():
    result=[]
    for name in ("workspaces","plans","maps","locations"):
        path="files/"+name+".record"
        # exec-out can return zero even when the remote cat fails; check
        # existence using adb shell, which propagates remote exit status.
        for suffix in ("",".bak",".new"):
            probe=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e",path+suffix],capture_output=True,timeout=30)
            assert probe.returncode in (0,1) and not probe.stderr.strip() and not probe.stdout.strip(), "Unexpected record existence probe"
            if suffix:
                assert probe.returncode==1, "Unexpected record sidecar"
            else:
                exists=probe.returncode==0
        if exists:
            data=adb("exec-out","run-as",PACKAGE,"cat",path)
            assert data.startswith(b"eden-local\n1\n"), "Unexpected record content"
            result.append(data)
        else:
            result.append(None)
    return tuple(result)
path=Path("android/build/er06-transfer/received.edenready")
raw=path.read_bytes()
assert raw.startswith(b"eden-ready-encrypted-v1\n")
assert hashlib.sha256(raw).hexdigest()==path.with_suffix(".sha256").read_text(encoding="ascii").strip()
target="/sdcard/Download/received.edenready"
probe=subprocess.run(["adb","-s",SERIAL,"shell","test","-e",target],capture_output=True,timeout=30)
assert probe.returncode==1 and not probe.stderr.strip()
stop()
initial=snapshot()
print("RECEIVER_BASELINE:",[None if x is None else len(x) for x in initial],flush=True)
assert initial==(None,None,None,None), "Receiver not fresh"
adb("push",str(path),target)
assert adb("exec-out","cat",target)==raw
wifi=shell("settings","get","global","wifi_on")
mobile=shell("settings","get","global","mobile_data")
airplane=shell("settings","get","global","airplane_mode_on")
assert wifi in ("0","1") and mobile in ("0","1") and airplane in ("0","1")
def offline_state():
    return tuple(shell("settings","get","global",key) for key in ("airplane_mode_on","wifi_on","mobile_data"))
def network_isolated():
    return connectivity_isolated(offline_state(),shell("dumpsys","connectivity"))
def verify_offline(stage):
    state=offline_state()
    dump=shell("dumpsys","connectivity")
    print("RECEIVER_RADIOS",stage,state,flush=True)
    isolated=connectivity_isolated(state,dump)
    print("RECEIVER_CONNECTIVITY",stage,"isolated Time-of-check snapshot:",isolated,flush=True)
    if not isolated:
        print("RECEIVER_CONNECTIVITY_DIAGNOSTIC",stage,repr(dump[:12000]),flush=True)
    assert isolated, "Receiver network isolation not confirmed: "+stage
try:
    shell("cmd","connectivity","airplane-mode","enable")
    deadline=time.monotonic()+90
    while time.monotonic()<deadline:
        shell("svc","wifi","disable")
        shell("svc","data","disable")
        if network_isolated(): break
        time.sleep(1)
    verify_offline("before import")
    launch()
    node("Workspaces ready")
    node("Create your first workspace.")
    tap_node("Open package",scroll=True)
    tap_node("Choose encrypted test package",scroll=True)
    if not any(n.get("text")=="Downloads" for n in picker_nodes()):
        tap_node("Show roots")
        tap_node("Downloads")
    tap_node("received.edenready",scroll=True)
    node("Encrypted file selected. Enter sharing passphrase.")
    tap_node("Enter sharing passphrase",scroll=True)
    enter_secret(0,"SyntheticPassphrase01",1)
    tap_node("Unlock package")
    top()
    node("Package validated. Review before importing.")
    assert snapshot()==(None,None,None,None)
    tap_node("Import as independent workspace",scroll=True)
    node("Create a new workspace named Synthetic Restart using the reviewed synthetic package? Existing workspaces will not be overwritten.")
    tap_node("Confirm import")
    top()
    node("Independent workspace imported")
    saved=snapshot()
    assert all(saved)
    assert b"91b98d01-0782-40b2-a738-2a38e4691552" not in b"".join(saved)
    stop()
    launch()
    node("Workspaces ready")
    # An empty receiver may select the first imported workspace automatically.
    if not any(n.get("text")=="Synthetic Restart · Residence · Selected" for n in picker_nodes()):
        tap_node("Synthetic Restart · Residence",scroll=True)
    node("Synthetic Restart · Residence · Selected")
    top()
    tap_node("Quick Response",scroll=True)
    tap_node("RestartPlan")
    node("SyntheticWeather",scroll=True)
    assert snapshot()[1:]==saved[1:]
    verify_offline("after cold restart")
    print("INDEPENDENT_RECEIVER PASS: separate fresh emulator, exact transferred ciphertext, offline import and cold restart response",flush=True)
finally:
    shell("cmd","connectivity","airplane-mode","enable" if airplane=="1" else "disable")
    shell("svc","wifi","enable" if wifi=="1" else "disable")
    shell("svc","data","enable" if mobile=="1" else "disable")
    shell("am","force-stop",PACKAGE)
    shell("rm","-f",target,XML)
