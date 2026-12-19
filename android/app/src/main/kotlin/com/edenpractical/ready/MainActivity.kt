package com.edenpractical.ready

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import com.edenpractical.ready.core.*
import java.io.File
import java.util.concurrent.Executors

private object WorkspaceOwner {
    val worker=Executors.newSingleThreadExecutor()
    private var store: LocalStore<WorkspaceBook>?=null
    private var locationStore: LocalStore<LocationDirectory>?=null
    fun locations(dir: File): LocalStore<LocationDirectory> = locationStore ?: LocalStore(
        AtomicRecordBackend(File(dir,"locations.record")),1,LocationDirectoryCodec,{LocationDirectory()},{true},1048576
    ).also {locationStore=it}
    private var planStore: LocalStore<PlanCatalog>?=null
    fun plans(dir: File): LocalStore<PlanCatalog> = planStore ?: LocalStore(
        AtomicRecordBackend(File(dir,"plans.record")),1,PlanCatalogCodec,{PlanCatalog()},{true},1048576
    ).also {planStore=it}
    private var mapStore: LocalStore<MapCatalog>?=null
    fun maps(dir: File): LocalStore<MapCatalog> = mapStore ?: LocalStore(
        AtomicRecordBackend(File(dir,"maps.record")),1,MapCatalogCodec,{MapCatalog()},{true},1048576
    ).also {mapStore=it}
    fun get(dir: File): LocalStore<WorkspaceBook> = store ?: LocalStore(
        AtomicRecordBackend(File(dir,"workspaces.record")),1,WorkspaceCodec,
        {WorkspaceBook()},{it.valid()}).also {store=it}
}
class MainActivity : ComponentActivity() {
    private var book by mutableStateOf(WorkspaceBook())
    private var maps by mutableStateOf(MapCatalog())
    private var plans by mutableStateOf(PlanCatalog())
    private var locations by mutableStateOf(LocationDirectory())
    private var locationWritable by mutableStateOf(false)
    private var planWritable by mutableStateOf(false)
    private var mapWritable by mutableStateOf(false)
    private var busy by mutableStateOf(true)
    private var writable by mutableStateOf(false)
    private var active by mutableStateOf(false)
    private var status by mutableStateOf("Loading workspaces")
    private val main=Handler(Looper.getMainLooper())
    private val foreground=ForegroundGate()
    internal fun foregroundLease(): Long?=foreground.current()
    internal fun acceptsForegroundLease(lease: Long): Boolean=foreground.accepts(lease)
    override fun onResume(){super.onResume();active=foreground.enter()!=null}
    override fun onPause(){foreground.leave();active=false;super.onPause()}
    override fun onDestroy(){foreground.close();super.onDestroy()}
    private fun load(){
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            val recovery=ImportTransaction(AndroidImportBackend(dir)).recover()
            if(recovery==ImportTransaction.Status.BLOCKED) {
                main.post { if(!isDestroyed) {
                    writable=false;mapWritable=false;planWritable=false;locationWritable=false
                    busy=false
                    status="Import recovery unavailable. Saved records preserved; access disabled."
                } }
                return@execute
            }
            val result=WorkspaceOwner.get(dir).read()
            val loadedMaps=WorkspaceOwner.maps(dir).read()
            val loadedPlans=WorkspaceOwner.plans(dir).read()
            val loadedLocations=WorkspaceOwner.locations(dir).read()
            main.post { if(!isDestroyed){
                writable=result.status in setOf(ReadStatus.EMPTY,ReadStatus.OK)
                if(writable) book=result.value
                mapWritable=writable && loadedMaps.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) && loadedMaps.value.documents.all { d -> result.value.entries.any { it.id==d.workspaceId } }
                if(mapWritable) maps=loadedMaps.value
                planWritable=writable && loadedPlans.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) && loadedPlans.value.plans.all { p -> book.entries.any { it.id==p.workspaceId } }
                if(planWritable) plans=loadedPlans.value
                locationWritable=writable && loadedLocations.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                    loadedLocations.value.locations.all { l -> book.entries.any { it.id==l.workspaceId } }
                if(locationWritable) locations=loadedLocations.value
                busy=false
                status=if(!writable) "Workspace record unavailable. Original preserved; editing disabled." else if(recovery==ImportTransaction.Status.RECOVERED) "Import recovered. Workspaces ready" else "Workspaces ready"
            } }
        }
    }
    // Called only on the serialized worker. A pending or unreadable journal
    // excludes ordinary writes, including work queued by an older Activity.
    private fun ordinaryWritesAllowed(dir:File):Boolean =
        AndroidImportBackend(dir).ordinaryWritesAllowed()
    private fun blockForRecovery(confirmed:((Boolean)->Unit)?=null) {
        main.post { if(!isDestroyed) {
            writable=false;mapWritable=false;planWritable=false;locationWritable=false
            busy=false;status="Import recovery required. Restart to verify saved records."
            confirmed?.invoke(false)
        } }
    }
    private fun change(operation:(WorkspaceBook)->WorkspaceBook){
        if(busy||!writable||!active)return
        busy=true;status="Saving workspace"
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            if(!ordinaryWritesAllowed(dir)){blockForRecovery();return@execute}
            val store=WorkspaceOwner.get(dir)
            val before=store.read()
            val next=if(before.status in setOf(ReadStatus.OK,ReadStatus.EMPTY)) runCatching {operation(before.value)}.getOrNull() else null
            val result=if(next!=null) store.write(next) else WriteStatus.INVALID
            val after=store.read()
            main.post { if(!isDestroyed){
                if(after.status in setOf(ReadStatus.OK,ReadStatus.EMPTY)) book=after.value
                writable=after.status in setOf(ReadStatus.OK,ReadStatus.EMPTY) && result in setOf(WriteStatus.OK,WriteStatus.INVALID)
                busy=false
                status=if(result==WriteStatus.OK && after.status==ReadStatus.OK && after.value==next) "Workspace saved" else "Workspace change not confirmed."
            } }
        }
    }
    private fun saveMaps(next:MapCatalog, confirmed:(Boolean)->Unit){
        if(busy||!writable||!mapWritable||!active){confirmed(false);return}
        val expected=maps
        busy=true;status="Saving map"
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            if(!ordinaryWritesAllowed(dir)){blockForRecovery(confirmed);return@execute}
            val store=WorkspaceOwner.maps(dir)
            val before=store.read()
            val workspaces=WorkspaceOwner.get(dir).read()
            val valid=before.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                MapCatalogCodec.same(expected,before.value) &&
                workspaces.status==ReadStatus.OK &&
                next.documents.all { d -> workspaces.value.entries.any { it.id==d.workspaceId } }
            val result=if(valid) store.write(next) else WriteStatus.BLOCKED
            val after=store.read()
            val ok=result==WriteStatus.OK && after.status==ReadStatus.OK && MapCatalogCodec.same(next,after.value)
            main.post { if(!isDestroyed){
                val readable=after.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                    after.value.documents.all { d -> book.entries.any { it.id==d.workspaceId } }
                if(readable) maps=after.value
                mapWritable=readable && (ok || result==WriteStatus.INVALID)
                busy=false
                status=if(ok) "Map saved" else "Map change not confirmed. Original record preserved where recoverable."
                confirmed(ok)
            } }
        }
    }
    private fun savePlans(next:PlanCatalog, confirmed:(Boolean)->Unit){
        if(busy||!writable||!planWritable||!active){confirmed(false);return}
        val expected=plans
        busy=true;status="Saving plan"
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            if(!ordinaryWritesAllowed(dir)){blockForRecovery(confirmed);return@execute}
            val store=WorkspaceOwner.plans(dir)
            val before=store.read()
            val workspaces=WorkspaceOwner.get(dir).read()
            val valid=before.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                PlanCatalogCodec.same(expected,before.value) &&
                workspaces.status==ReadStatus.OK &&
                next.plans.all { d -> workspaces.value.entries.any { it.id==d.workspaceId } }
            val result=if(valid) store.write(next) else WriteStatus.BLOCKED
            val after=store.read()
            val ok=result==WriteStatus.OK && after.status==ReadStatus.OK && PlanCatalogCodec.same(next,after.value)
            main.post { if(!isDestroyed){
                val readable=after.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                    after.value.plans.all { d -> book.entries.any { it.id==d.workspaceId } }
                if(readable) plans=after.value
                planWritable=readable && (ok || result==WriteStatus.INVALID)
                busy=false
                status=if(ok) "Plan saved" else "Plan change not confirmed. Original record preserved where recoverable."
                confirmed(ok)
            } }
        }
    }
    private fun saveLocations(next:LocationDirectory, confirmed:(Boolean)->Unit){
        if(busy||!writable||!locationWritable||!active){confirmed(false);return}
        val expected=locations
        busy=true;status="Saving location"
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            if(!ordinaryWritesAllowed(dir)){blockForRecovery(confirmed);return@execute}
            val store=WorkspaceOwner.locations(dir)
            val before=store.read()
            val workspaces=WorkspaceOwner.get(dir).read()
            val valid=before.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                LocationDirectoryCodec.same(expected,before.value) &&
                workspaces.status==ReadStatus.OK &&
                next.locations.all { d -> workspaces.value.entries.any { it.id==d.workspaceId } }
            val result=if(valid) store.write(next) else WriteStatus.BLOCKED
            val after=store.read()
            val ok=result==WriteStatus.OK && after.status==ReadStatus.OK && LocationDirectoryCodec.same(next,after.value)
            main.post { if(!isDestroyed){
                val readable=after.status in setOf(ReadStatus.EMPTY,ReadStatus.OK) &&
                    after.value.locations.all { d -> book.entries.any { it.id==d.workspaceId } }
                if(readable) locations=after.value
                locationWritable=readable && (ok || result==WriteStatus.INVALID)
                busy=false
                status=if(ok) "Location saved" else "Location change not confirmed. Original record preserved where recoverable."
                confirmed(ok)
            } }
        }
    }
    private fun importCopy(raw:ByteArray,name:String,confirmed:(Boolean)->Unit) {
        if(busy||!active||!writable||!planWritable||!mapWritable||!locationWritable||
            packageName!="com.edenpractical.ready.debug" ||
            (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0) {
            confirmed(false);return
        }
        val expected=PortableImport.Snapshot(book,plans,maps,locations)
        val frozen=raw.copyOf()
        val dir=filesDir
        busy=true;status="Importing independent workspace"
        WorkspaceOwner.worker.execute {
            val backend=AndroidImportBackend(dir)
            var safeRejection=false
            val outcome=runCatching {
                require(ordinaryWritesAllowed(dir))
                val before=ImportTransaction.Record.entries.associateWith {backend.read(it)}
                fun record(text:String)=("eden-local\n1\n"+text).toByteArray(Charsets.UTF_8)
                val old=mapOf(
                    ImportTransaction.Record.WORKSPACE to record(WorkspaceCodec.encode(expected.book)),
                    ImportTransaction.Record.PLANS to record(PlanCatalogCodec.encode(expected.plans)),
                    ImportTransaction.Record.MAPS to record(MapCatalogCodec.encode(expected.maps)),
                    ImportTransaction.Record.LOCATIONS to record(LocationDirectoryCodec.encode(expected.locations)))
                val empty=mapOf(
                    ImportTransaction.Record.WORKSPACE to expected.book.entries.isEmpty(),
                    ImportTransaction.Record.PLANS to expected.plans.plans.isEmpty(),
                    ImportTransaction.Record.MAPS to expected.maps.documents.isEmpty(),
                    ImportTransaction.Record.LOCATIONS to expected.locations.locations.isEmpty())
                require(before.all { (key,value)->if(value==null)empty.getValue(key) else value.contentEquals(old.getValue(key))})
                // Only a rejected candidate against an exact, journal-free baseline
                // may leave the current UI writable. No transaction has begun.
                val next=try { PortableImport.independentCopy(frozen,expected,name) }
                    catch(e:IllegalArgumentException) {safeRejection=true;throw e}
                val candidate=mapOf(
                    ImportTransaction.Record.WORKSPACE to record(WorkspaceCodec.encode(next.book)),
                    ImportTransaction.Record.PLANS to record(PlanCatalogCodec.encode(next.plans)),
                    ImportTransaction.Record.MAPS to record(MapCatalogCodec.encode(next.maps)),
                    ImportTransaction.Record.LOCATIONS to record(LocationDirectoryCodec.encode(next.locations)))
                val result=ImportTransaction(backend).commit(before,candidate)
                require(result==ImportTransaction.Status.COMMITTED)
                next
            }.getOrNull()
            main.post {
                if(!isDestroyed) {
                if(outcome!=null) {
                    book=outcome.book;plans=outcome.plans;maps=outcome.maps;locations=outcome.locations
                    busy=false;status="Independent workspace imported"
                } else if(safeRejection) {
                    busy=false;status="Import rejected. Saved records unchanged."
                } else {
                    writable=false;mapWritable=false;planWritable=false;locationWritable=false
                    busy=false;status="Import not confirmed. Restart to verify saved records."
                }
                }
                confirmed(outcome!=null)
            }
        }
    }
    internal lateinit var exportOperation:ExportOperation
        private set
    private val exportPicker=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")) {uri->
        exportOperation.result(uri,applicationContext.contentResolver,
            packageName=="com.edenpractical.ready.debug" &&
                (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0)
    }
    internal lateinit var importOperation:ImportOperation
        private set
    private data class SharingState(val export:ExportOperation,val import:ImportOperation)
    private val importPicker=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) {uri->
        importOperation.result(uri,applicationContext.contentResolver,
            packageName=="com.edenpractical.ready.debug" &&
                (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0)
    }
    override fun onRetainCustomNonConfigurationInstance():Any = SharingState(exportOperation,importOperation)
    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState)
        val retained=lastCustomNonConfigurationInstance as? SharingState
        exportOperation=retained?.export ?: ExportOperation()
        importOperation=retained?.import ?: ImportOperation()
        enableEdgeToEdge();load()
        setContent { MaterialTheme {
            WorkspaceScreen(book,busy,writable&&active,status,
                onCreate={name,category->change {it.add(name,category)}},
                onSelect={id->change {it.select(id)}},persistedMaps=maps,onSaveMaps={next,confirmed->saveMaps(next,confirmed)},
                mapAvailable=mapWritable,persistedPlans=plans,planAvailable=planWritable,
                onSavePlans={next,confirmed->savePlans(next,confirmed)},
                persistedLocations=locations,locationAvailable=locationWritable,
                onSaveLocations={next,confirmed->saveLocations(next,confirmed)},
                onImportCopy={raw,name,confirmed->importCopy(raw,name,confirmed)},
                exportOperation=exportOperation,onExportDestination={exportPicker.launch(it)},
                importOperation=importOperation,onImportSource={importPicker.launch(it)})
        } }
    }
}
