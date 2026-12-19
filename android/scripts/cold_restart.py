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
    # Create a geographic location using only the production editor.
    for suffix in ("",".bak",".new"):
        result=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e","files/locations.record"+suffix],capture_output=True,timeout=30)
        if result.returncode!=1 or result.stderr.strip(): raise RuntimeError("Existing location record; refusing fixture")
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Maps")
    tap_node("Saved locations")
    for field,value in (("Location name","RestartLocation"),("Street address","SyntheticAddress"),
                        ("Latitude","12.5"),("Longitude","-45.25"),("Location notes","SyntheticNotes")):
        tap_node(field,scroll=True)
        shell("input","text",value)
        shell("input","keyevent","4")
    tap_node("Create location",scroll=True)
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        try:
            if location_record().startswith(b"eden-local\n1\nlocations-v1\n"): break
        except subprocess.CalledProcessError: pass
        time.sleep(.25)
    saved_location=location_record()
    assert saved_location.startswith(b"eden-local\n1\nlocations-v1\n")
    fields=saved_location.decode().splitlines()[3].split("|")
    assert len(fields)==9 and fields[0]=="L" and fields[2]==wid
    for index,value in ((3,b"RestartLocation"),(5,b"SyntheticAddress"),(8,b"SyntheticNotes")):
        assert fields[index]==base64.urlsafe_b64encode(value).decode().rstrip("=")
    assert fields[6:8]==["12.5","-45.25"]
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Maps")
    # Geographic view defaults to Map Studio on a new process.
    tap_node("Saved locations")
    node("RestartLocation",scroll=True)
    node("SyntheticAddress",scroll=True)
    node("12.5, -45.25",scroll=True)
    assert location_record()==saved_location
    assert plan_record()==saved_plan
    assert map_record()==saved
    assert record()==expected
    # Keep offline acceptance mandatory, but defer a failure until after independent sharing checks.
    offline_error=None
    try:
        # Verify actual local response access with emulator radios disabled.
        # Restore the fixture's original radio settings even on assertion failure.
        wifi=shell("settings","get","global","wifi_on")
        mobile=shell("settings","get","global","mobile_data")
        assert wifi in ("0","1") and mobile in ("0","1")
        try:
            shell("svc","wifi","disable")
            shell("svc","data","disable")
            deadline=time.monotonic()+60
            while time.monotonic()<deadline:
                if shell("settings","get","global","wifi_on")=="0" and shell("settings","get","global","mobile_data")=="0": break
                shell("svc","wifi","disable")
                shell("svc","data","disable")
                time.sleep(1)
            assert shell("settings","get","global","wifi_on")=="0"
            assert shell("settings","get","global","mobile_data")=="0", "Radio disable not confirmed: "+shell("settings","get","global","mobile_data")
            stop()
            launch()
            node("Workspaces ready")
            tap_node("Quick Response")
            tap_node("RestartPlan")
            node("SyntheticWeather")
            node("No instructions saved.",scroll=True)
            assert record()==expected and map_record()==saved
            assert plan_record()==saved_plan and location_record()==saved_location
            print("OFFLINE_RESPONSE PASS: saved plan opened after cold restart with Wi-Fi and mobile data disabled; no record changes",flush=True)
        finally:
            shell("svc","wifi","enable" if wifi=="1" else "disable")
            shell("svc","data","enable" if mobile=="1" else "disable")
    except Exception as exc:
        offline_error=exc
        print("OFFLINE_RESPONSE FAIL (deferred):",repr(exc),flush=True)
    # Never proceed with a potentially modified storage baseline.
    assert record()==expected and map_record()==saved
    assert plan_record()==saved_plan and location_record()==saved_location
    # Synthetic pending journal, with two records already replaced. Only on the
    # guarded disposable emulator, while the application process is stopped.
    # The actual native startup path must complete the remaining two writes.
    import hashlib
    stop()
    def put_fixture(path, data, exclusive=False):
        cmd="umask 077; "+("set -C; " if exclusive else "")+"cat > "+path
        subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"sh","-c","'"+cmd+"'"],
                       input=data,check=True,timeout=30)
    def b64(data):
        return base64.urlsafe_b64encode(data).rstrip(b"=")
    second_wid="f86ee06b-7d9b-4eac-b1f9-ecae9cbd53b2"
    second_label=b64(b"Synthetic Recovered").decode()
    new_workspace=expected+f"\n{second_wid}|RESIDENCE|{second_label}".encode()
    new_plan_id="f86ee06b-7d9b-4eac-b1f9-ecae9cbd53b3"
    new_map_id="f86ee06b-7d9b-4eac-b1f9-ecae9cbd53b4"
    new_location_id="f86ee06b-7d9b-4eac-b1f9-ecae9cbd53b5"
    # Preserve the original selected workspace and append valid synthetic data.
    def append_before_selections(record_bytes, row):
        rows=record_bytes.split(b"\n")
        index=next((i for i,line in enumerate(rows) if line.startswith(b"S|")),len(rows))
        rows.insert(index,row)
        return b"\n".join(rows)
    new_plan=append_before_selections(saved_plan,f"P|{new_plan_id}|{second_wid}|{b64(b'RecoveredPlan').decode()}||".encode())
    new_map=append_before_selections(saved,f"M|{new_map_id}|{second_wid}|{b64(b'RecoveredMap').decode()}".encode())
    new_location=saved_location+f"\nL|{new_location_id}|{second_wid}|{b64(b'RecoveredShelter').decode()}|SHELTER||||".encode()
    entries=(("WORKSPACE",expected,new_workspace),("PLANS",saved_plan,new_plan),
             ("MAPS",saved,new_map),("LOCATIONS",saved_location,new_location))
    body=b"\n".join(name.encode()+b"|"+b64(before)+b"|"+b64(after) for name,before,after in entries)
    journal=b"eden-import-journal-v1\n"+b64(hashlib.sha256(body).digest())+b"\n"+body
    for suffix in ("",".bak",".new"):
        probe=subprocess.run(["adb","-s",SERIAL,"shell","run-as",PACKAGE,"test","-e","files/import.journal"+suffix],
                             capture_output=True,timeout=30)
        if probe.returncode!=1 or probe.stderr.strip(): raise RuntimeError("Existing journal; refusing fixture")
    put_fixture("files/import.journal",journal,exclusive=True)
    put_fixture("files/workspaces.record",new_workspace)
    put_fixture("files/plans.record",new_plan)
    launch()
    try:
        node("Import recovered. Workspaces ready")
    except RuntimeError:
        shell("uiautomator","dump",XML)
        print("RECOVERY_UI:", [n.get("text") for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node") if n.get("text")],flush=True)
        raise
    node("Synthetic Recovered · Residence")
    assert record()==new_workspace and plan_record()==new_plan
    assert map_record()==new_map and location_record()==new_location
    stop()
    launch()
    node("Workspaces ready")
    assert record()==new_workspace and plan_record()==new_plan
    assert map_record()==new_map and location_record()==new_location
    print("IMPORT_COLD_RESTART PASS: pending journal recovered all four records; repeat restart preserved exact bytes",flush=True)
    # Real system document picker: cancel once, then save a synthetic workspace.
    # No cloud destination or external account; use disposable emulator Downloads.
    tap_node("Prepare export",scroll=True)
    tap_node("Entire workspace",scroll=True)
    tap_node("Preview package",scroll=True)
    tap_node("Save test package",scroll=True)
    tap_node("Choose destination")
    # Wait for actual external picker before sending Back; then reset scroll to notice.
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        shell("uiautomator","dump",XML)
        if any("documentsui" in n.get("package","").lower() for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node")): break
        time.sleep(.5)
    else:
        print("PICKER_DIAGNOSTIC:",[(n.get("package"),n.get("text"),n.get("content-desc")) for n in ET.fromstring(adb("exec-out","cat",XML)).iter("node")],flush=True)
        raise RuntimeError("Native create picker never appeared")
    shell("input","keyevent","4")
    # Notice is at top of the scrollable screen, not near the confirmation button.
    dims=shell("wm","size")
    w,h=map(int,re.findall(r"(\d+)x(\d+)",dims)[-1])
    for _ in range(5):
        shell("input","swipe",str(w//2),str(h//3),str(w//2),str(h*3//4),"350")
    node("Export cancelled.")
    tap_node("Save test package",scroll=True)
    tap_node("Choose destination")
    # Android DocumentsUI normally starts in Downloads for a new create request.
    # Use the navigation drawer explicitly if another root is selected.
    def picker_nodes():
        shell("uiautomator","dump",XML)
        return list(ET.fromstring(adb("exec-out","cat",XML)).iter("node"))
    deadline=time.monotonic()+25
    filename=None
    while time.monotonic()<deadline:
        nodes=picker_nodes()
        names=[n.get("text","") for n in nodes]
        filename=next((n.get("text") for n in nodes if n.get("resource-id")=="android:id/title" and re.fullmatch(r"EdenReady-[0-9a-f]{8}[.]edenready",n.get("text",""))),None)
        if filename: break
        time.sleep(.5)
    if not filename:
        print("PICKER_FILENAME_DIAGNOSTIC:",[(n.get("package"),n.get("text"),n.get("resource-id"),n.get("content-desc")) for n in nodes],flush=True)
    assert filename, "Native picker filename unavailable"
    # Use the local Downloads root, not any remote provider.
    nodes=picker_nodes()
    if not any(n.get("text")=="Downloads" for n in nodes):
        tap_node("Show roots")
        tap_node("Downloads")
    target="/sdcard/Download/"+filename
    probe=subprocess.run(["adb","-s",SERIAL,"shell","test","-e",target],capture_output=True,timeout=30)
    assert probe.returncode==1 and not probe.stderr.strip(), "Existing destination; refusing overwrite"
    try:
        tap_node("SAVE")
    except RuntimeError:
        tap_node("Save")
    # Establish destination evidence independently of scroll position.
    deadline=time.monotonic()+25
    exported=None
    while time.monotonic()<deadline:
        probe=subprocess.run(["adb","-s",SERIAL,"exec-out","cat",target],capture_output=True,timeout=30)
        if probe.returncode==0 and probe.stdout.startswith(b"eden-ready-package-v1"):
            exported=probe.stdout
            break
        time.sleep(.5)
    print("EXPORT_DESTINATION_DIAGNOSTIC:",filename,"bytes",len(exported) if exported else 0,flush=True)
    # Swipe over the outer content edge, avoiding editable fields that consume gestures.
    for _ in range(8):
        shell("input","swipe",str(w//12),str(h//4),str(w//12),str(h*4//5),"400")
    node("Package saved and verified.")
    assert exported is not None, "No exported package at selected local destination"
    rows=exported.split(b"\n")
    assert rows[0]==b"eden-ready-package-v1" and len(rows)==7
    assert rows[-1]==b"END|"+hashlib.sha256(b"\n".join(rows[:-1])).hexdigest().encode()
    sections={}
    for row in rows[2:-1]:
        kind,length,digest,payload=row.split(b"|",3)
        value=base64.urlsafe_b64decode(payload+b"="*((-len(payload))%4))
        assert len(value)==int(length) and hashlib.sha256(value).hexdigest().encode()==digest
        sections[kind]=value
    assert set(sections)=={b"workspace",b"plans",b"maps",b"locations"}
    for kind,original in ((b"workspace",expected),(b"plans",saved_plan),(b"maps",saved),(b"locations",saved_location)):
        assert sections[kind]==original.split(b"\n",2)[2], "Export scope or payload mismatch"
    assert record()==new_workspace and plan_record()==new_plan
    assert map_record()==new_map and location_record()==new_location
    print("NATIVE_EXPORT PASS: system picker cancellation and local document creation; verified package bytes and unchanged records",flush=True)
    # Reopen the actual exported file through the receiving UI, never seed import records.
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Open package",scroll=True)
    tap_node("Choose test package",scroll=True)
    # The document picker may restore its last local root.
    if not any(n.get("text")=="Downloads" for n in picker_nodes()):
        tap_node("Show roots")
        tap_node("Downloads")
    tap_node(filename,scroll=True)
    node("Package validated. Review before importing.",scroll=True)
    tap_node("Import as independent workspace",scroll=True)
    tap_node("Cancel")
    assert record()==new_workspace and plan_record()==new_plan
    assert map_record()==new_map and location_record()==new_location
    # Confirm the actual editable value and focus, not merely the field label.
    field=node("Synthetic Restart",scroll=True)
    assert field.get("class")=="android.widget.EditText", "Expected editable synthetic default name"
    tap_node("Synthetic Restart")
    deadline=time.monotonic()+10
    while time.monotonic()<deadline:
        field=node("Synthetic Restart")
        if field.get("focused")=="true": break
        time.sleep(.2)
    assert field.get("focused")=="true", "Import name field not focused"
    shell("input","keyevent","KEYCODE_MOVE_END")
    for _ in range(len("Synthetic Restart")):
        shell("input","keyevent","67")
    shell("input","text","ImportedSynthetic")
    node("ImportedSynthetic")
    shell("input","keyevent","4")
    tap_node("Import as independent workspace",scroll=True)
    node("Create a new workspace named ImportedSynthetic using the reviewed synthetic package? Existing workspaces will not be overwritten.")
    tap_node("Confirm import")
    for _ in range(5):
        shell("input","swipe",str(w//2),str(h//3),str(w//2),str(h*3//4),"350")
    node("Independent workspace imported")
    imported_workspace=record()
    imported_plan=plan_record()
    imported_map=map_record()
    imported_location=location_record()
    workspace_rows=imported_workspace.split(b"\n")
    assert workspace_rows[:5]==new_workspace.split(b"\n")
    assert len(workspace_rows)==6
    imported_id,category,imported_name=workspace_rows[-1].split(b"|")
    assert category==b"RESIDENCE" and imported_id not in (wid.encode(),second_wid.encode())
    assert imported_name==b64(b"ImportedSynthetic")
    for before,after in ((new_plan,imported_plan),(new_map,imported_map),(new_location,imported_location)):
        assert all(row in after.split(b"\n") for row in before.split(b"\n"))
        assert imported_id in after and before!=after
    stop()
    launch()
    node("Workspaces ready")
    tap_node("ImportedSynthetic · Residence",scroll=True)
    node("ImportedSynthetic · Residence · Selected")
    # Selection can leave the Home list scrolled below its response shortcuts.
    # Return to the top using the outer content edge, avoiding editable fields.
    for _ in range(8):
        shell("input","swipe",str(w//12),str(h//3),str(w//12),str(h*3//4),"350")
    tap_node("Quick Response",scroll=True)
    tap_node("RestartPlan")
    node("SyntheticWeather",scroll=True)
    assert plan_record()==imported_plan and map_record()==imported_map and location_record()==imported_location
    shell("rm","-f",target)
    print("NATIVE_IMPORT PASS: actual received document imported as independent workspace; prior resources preserved and response reopened after restart",flush=True)
    print("LOCATION_COLD_RESTART PASS: UI-created address and coordinates reopened after real process stop; all four records retained exactly",flush=True)
    print("PLAN_COLD_RESTART PASS: UI-created and edited plan reopened after real process stop; exact plan, map and workspace bytes retained",flush=True)
    print("MAP_COLD_RESTART PASS: UI-created map with exit geometry reopened after real process stop; exact bytes retained",flush=True)
    print("COLD_RESTART PASS: seeded synthetic workspace reopened after real process stop; exact bytes retained",flush=True)
    # Encrypted UI roundtrip: use the original workspace, never a seeded import.
    # Password below is public synthetic test data, not a real credential.
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Synthetic Restart · Residence",scroll=True)
    node("Synthetic Restart · Residence · Selected")
    def top():
        for _ in range(8):
            shell("input","swipe",str(w//12),str(h//3),str(w//12),str(h*3//4),"350")
    top()
    baseline=(record(),plan_record(),map_record(),location_record())
    tap_node("Prepare export",scroll=True)
    tap_node("Entire workspace",scroll=True)
    tap_node("Preview package",scroll=True)
    tap_node("Protect test package",scroll=True)
    secret="SyntheticPassphrase01"
    # Labels may be separate accessibility nodes. Focus the actual editable
    # field by its index, dismiss the IME between fields, and verify focus
    # and masked length before proceeding. Never print entered characters.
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
    enter_secret(0,secret,2)
    enter_secret(1,secret,2)
    assert node("Protect package").get("enabled")=="true"
    tap_node("Protect package")
    top()
    node("Encrypted package ready. Choose a destination.")
    tap_node("Save encrypted test package",scroll=True)
    deadline=time.monotonic()+25
    encrypted_name=None
    while time.monotonic()<deadline:
        nodes=picker_nodes()
        encrypted_name=next((n.get("text") for n in nodes if n.get("resource-id")=="android:id/title" and re.fullmatch(r"EdenReady-Protected-[0-9a-f]{8}[.]edenready",n.get("text",""))),None)
        if encrypted_name: break
        time.sleep(.5)
    assert encrypted_name, "Encrypted native filename unavailable"
    if not any(n.get("text")=="Downloads" for n in nodes):
        tap_node("Show roots")
        tap_node("Downloads")
    encrypted_target="/sdcard/Download/"+encrypted_name
    probe=subprocess.run(["adb","-s",SERIAL,"shell","test","-e",encrypted_target],capture_output=True,timeout=30)
    assert probe.returncode==1 and not probe.stderr.strip(), "Existing encrypted destination"
    tap_node("SAVE")
    top()
    node("Package saved and verified.")
    encrypted_bytes=adb("exec-out","cat",encrypted_target)
    assert encrypted_bytes.startswith(b"eden-ready-encrypted-v1\n")
    assert len(encrypted_bytes)>67
    assert b"eden-ready-package-v1" not in encrypted_bytes
    assert b"Synthetic Restart" not in encrypted_bytes
    assert baseline==(record(),plan_record(),map_record(),location_record())
    print("ENCRYPTED_NATIVE_EXPORT PASS: actual local ciphertext file and unchanged records",flush=True)
    stop()
    launch()
    node("Workspaces ready")
    tap_node("Open package",scroll=True)
    tap_node("Choose encrypted test package",scroll=True)
    if not any(n.get("text")=="Downloads" for n in picker_nodes()):
        tap_node("Show roots")
        tap_node("Downloads")
    tap_node(encrypted_name,scroll=True)
    node("Encrypted file selected. Enter sharing passphrase.")
    def unlock_with(value):
        tap_node("Enter sharing passphrase",scroll=True)
        enter_secret(0,value,1)
        assert node("Unlock package").get("enabled")=="true"
        tap_node("Unlock package")
        top()
    unlock_with("SyntheticPassphrase02")
    node("Unable to unlock package. Check the passphrase or file.")
    assert not any(n.get("text")=="Received information" for n in picker_nodes())
    assert baseline==(record(),plan_record(),map_record(),location_record())
    unlock_with(secret)
    node("Package validated. Review before importing.")
    assert baseline==(record(),plan_record(),map_record(),location_record())
    tap_node("Import as independent workspace",scroll=True)
    tap_node("Cancel")
    assert baseline==(record(),plan_record(),map_record(),location_record())
    field=node("Synthetic Restart",scroll=True)
    assert field.get("class")=="android.widget.EditText"
    tap_node("Synthetic Restart")
    assert node("Synthetic Restart").get("focused")=="true"
    shell("input","keyevent","KEYCODE_MOVE_END")
    for _ in range(len("Synthetic Restart")):
        shell("input","keyevent","67")
    shell("input","text","EncryptedSynthetic")
    node("EncryptedSynthetic")
    shell("input","keyevent","4")
    tap_node("Import as independent workspace",scroll=True)
    node("Create a new workspace named EncryptedSynthetic using the reviewed synthetic package? Existing workspaces will not be overwritten.")
    tap_node("Confirm import")
    top()
    node("Independent workspace imported")
    after=(record(),plan_record(),map_record(),location_record())
    assert after[0].split(b"\n")[:-1]==baseline[0].split(b"\n")
    encrypted_id,category,name=after[0].split(b"\n")[-1].split(b"|")
    assert category==b"RESIDENCE" and name==b64(b"EncryptedSynthetic")
    assert encrypted_id not in baseline[0]
    for before,current in zip(baseline[1:],after[1:]):
        assert all(row in current.split(b"\n") for row in before.split(b"\n"))
        assert encrypted_id in current
    stop()
    launch()
    node("Workspaces ready")
    tap_node("EncryptedSynthetic · Residence",scroll=True)
    node("EncryptedSynthetic · Residence · Selected")
    top()
    tap_node("Quick Response",scroll=True)
    tap_node("RestartPlan")
    node("SyntheticWeather",scroll=True)
    assert after[1:]==(plan_record(),map_record(),location_record())
    # Export only the verified synthetic ciphertext for the separate CI receiver.
    from pathlib import Path
    artifact=Path("android/build/er06-transfer")
    artifact.mkdir(parents=True,exist_ok=True)
    (artifact/"received.edenready").write_bytes(encrypted_bytes)
    (artifact/"received.sha256").write_text(hashlib.sha256(encrypted_bytes).hexdigest()+"\n",encoding="ascii")
    shell("rm","-f",encrypted_target)
    print("ENCRYPTED_NATIVE_IMPORT PASS: wrong password rejected, retry authenticated, explicit independent copy preserved originals and reopened response after restart",flush=True)
    if offline_error is not None:
        raise RuntimeError("Mandatory offline response acceptance failed; sharing results above are independent") from offline_error

finally:
    shell("am","force-stop",PACKAGE)
    shell("rm","-f",XML)
