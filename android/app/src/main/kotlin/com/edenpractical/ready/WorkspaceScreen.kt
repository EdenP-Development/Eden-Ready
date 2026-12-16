package com.edenpractical.ready

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

private fun WorkspaceCategory.displayName() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun WorkspaceScreen(book: WorkspaceBook, busy: Boolean, writable: Boolean, status: String,
                    onCreate: (String, WorkspaceCategory) -> Unit, onSelect: (String) -> Unit, persistedMaps: MapCatalog? = null,
                    onSaveMaps: ((MapCatalog, (Boolean) -> Unit) -> Unit)? = null,
                    mapAvailable:Boolean=true, persistedPlans:PlanCatalog?=null, planAvailable:Boolean=true,
                    onSavePlans: ((PlanCatalog, (Boolean)->Unit)->Unit)?=null,
                    persistedLocations:LocationDirectory?=null,locationAvailable:Boolean=true,
                    onSaveLocations: ((LocationDirectory,(Boolean)->Unit)->Unit)?=null,
                    onImportCopy: ((ByteArray,String,(Boolean)->Unit)->Unit)?=null,
                    exportOperation:ExportOperation?=null,onExportDestination:((String)->Unit)?=null,
                    importOperation:ImportOperation?=null,onImportSource:((Array<String>)->Unit)?=null) {
    var sessionLocations by remember {mutableStateOf(LocationDirectory())}
    val locations=persistedLocations ?: sessionLocations
    var geographic by rememberSaveable {mutableStateOf(false)}
    fun saveLocation(next:LocationDirectory,confirmed:()->Unit) {
        if(onSaveLocations==null){sessionLocations=next;confirmed()}
        else onSaveLocations(next){if(it)confirmed()}
    }
    var sessionPlans by remember { mutableStateOf(PlanCatalog()) }
    val plans=persistedPlans ?: sessionPlans
    fun savePlan(next:PlanCatalog,confirmed:()->Unit) {
        if(onSavePlans==null) {sessionPlans=next;confirmed()}
        else onSavePlans(next) {if(it) confirmed()}
    }
    var sessionMaps by remember { mutableStateOf(MapCatalog()) }
    val maps = persistedMaps ?: sessionMaps
    fun save(next: MapCatalog, confirmed: () -> Unit = {}) {
        if (onSaveMaps == null) { sessionMaps=next; confirmed() }
        else onSaveMaps(next) { ok -> if(ok) confirmed() }
    }
    val histories = remember { mutableStateMapOf<String, MapEditHistory>() }
    var page by rememberSaveable { mutableStateOf("Home") }
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(WorkspaceCategory.RESIDENCE.name) }
    var responsePlanId by rememberSaveable(book.selectedId) {mutableStateOf<String?>(null)}
    fun leaveResponse() {
        if(responsePlanId!=null) responsePlanId=null else page="Home"
    }
    BackHandler(page != "Home") { if(page=="Quick Response") leaveResponse() else page="Home" }
    Scaffold(bottomBar = {
        if(page!="Quick Response") NavigationBar {
            listOf("Home","Plans","Maps","Library").forEach { tab ->
                NavigationBarItem(selected = page == tab, onClick = { page = tab },
                    icon = { Text(tab.take(1)) }, label = { Text(tab) })
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            .verticalScroll(key(page,responsePlanId){rememberScrollState()}).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Eden Ready", style = MaterialTheme.typography.headlineMedium)
            Text("Engineering preview — synthetic workspaces only")
            Text(status)
            if(page!="Export" && page!="Quick Response" && exportOperation!=null) {
                if(exportOperation.saving)Text("Package export in progress")
                else if(exportOperation.notice.isNotEmpty())Text(exportOperation.notice)
            }
            val selected = book.entries.firstOrNull { it.id == book.selectedId }
            if(page == "Home") {
                Button(onClick={responsePlanId=null;page="Quick Response"},enabled=selected!=null && planAvailable && persistedPlans!=null,
                    modifier=Modifier.fillMaxWidth().heightIn(min=64.dp)){Text("Quick Response")}
                OutlinedButton(onClick={page="Export"},enabled=selected!=null && !busy,
                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Prepare export")}
                OutlinedButton(onClick={page="Import"},enabled=!busy,
                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Open package")}
                Text("Your workspaces", style = MaterialTheme.typography.titleLarge)
                if(book.entries.isEmpty()) Text("Create your first workspace.")
                book.entries.forEach { w ->
                    OutlinedButton(onClick = { onSelect(w.id) }, enabled = writable && !busy && w.id != book.selectedId,
                        modifier = Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                        Text(w.name + " · " + w.category.displayName() + if(w.id==book.selectedId) " · Selected" else "")
                    }
                }
                OutlinedTextField(value=name,onValueChange={ if(it.length<=80) name=it },label={Text("Workspace name")},
                    singleLine=true, enabled=writable && !busy, modifier=Modifier.fillMaxWidth())
                Text("Workspace category")
                WorkspaceCategory.entries.forEach { option ->
                    Row {
                        RadioButton(selected=category==option.name,onClick={category=option.name},enabled=writable && !busy)
                        TextButton(onClick={category=option.name},enabled=writable && !busy) {Text(option.displayName())}
                    }
                }
                Button(onClick={onCreate(name,WorkspaceCategory.valueOf(category))},
                    enabled=writable && !busy && name.isNotBlank() && name.none { it.isISOControl() } && book.entries.size<100) {
                    Text("Create workspace")
                }
            } else if(page=="Import") {
                PortableImportPreview(canImport=writable && !busy && mapAvailable && planAvailable && locationAvailable,onImportCopy=onImportCopy,
                    operation=importOperation,onSource=onImportSource)
                OutlinedButton(onClick={page="Home"}){Text("Return home")}
            } else if(page=="Quick Response") {
                Text("Quick Response",style=MaterialTheme.typography.headlineSmall)
                Text(selected?.name ?: "No workspace selected")
                OutlinedButton(onClick={leaveResponse()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
                    Text(if(responsePlanId==null) "Return home" else "Back to emergency plans")
                }
                if(selected==null || !planAvailable || persistedPlans==null) Text("Saved plans unavailable.")
                else {
                    val available=plans.forWorkspace(selected.id)
                    val chosen=available.firstOrNull {it.id==responsePlanId}
                    if(chosen!=null) QuickResponsePlan(chosen,locations,maps,locationAvailable,mapAvailable)
                    else {
                        if(responsePlanId!=null) Text("Selected plan unavailable.")
                        if(available.isEmpty()) Text("No saved emergency plans in this workspace.")
                        available.forEach {p->
                            Button(onClick={responsePlanId=p.id},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text(p.title)}
                        }
                    }
                }
            } else {
                Text(page,style=MaterialTheme.typography.titleLarge)
                Text(selected?.name ?: "Select a workspace from Home.")
                if(page=="Maps" && selected!=null) {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={geographic=false},enabled=geographic){Text("Map Studio")}
                        OutlinedButton(onClick={geographic=true},enabled=!geographic){Text("Saved locations")}
                    }
                }
                if(page=="Export" && selected!=null) {
                    PortableExportPreview(book,selected.id,plans,maps,locations,!busy && persistedPlans!=null &&
                        persistedMaps!=null && persistedLocations!=null && planAvailable && mapAvailable && locationAvailable,
                        operation=exportOperation,onDestination=onExportDestination)
                } else if(page=="Maps" && selected!=null && geographic) {
                    if(!locationAvailable) Text("Location record unavailable. Original preserved; editing disabled.")
                    else LocationDirectoryEditor(book,selected.id,locations,writable && !busy,persistedLocations!=null,::saveLocation)
                } else if(page=="Plans" && selected!=null) {
                    if(!planAvailable) Text("Plan record unavailable. Original preserved; editing disabled.")
                    else WorkspacePlanEditor(book,selected.id,plans,writable && !busy,persistedPlans!=null,::savePlan,locations,maps,locationAvailable,mapAvailable)
                } else if(page=="Maps" && selected!=null && !mapAvailable) {
                    Text("Map record unavailable. Original preserved; editing disabled.")
                } else if(page=="Maps" && selected!=null) {
                    WorkspaceMapCatalog(book, selected.id, maps, writable && !busy, persistedMaps != null) { save(it) }
                    val drawing = maps.selected(selected.id)
                    if (drawing != null) {
                        val history = (histories[drawing.id] ?: MapEditHistory(drawing)).record(drawing)
                        val editable = writable && !busy
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(enabled=editable && history.canUndo,onClick={
                                val next=history.undo()
                                save(maps.replace(selected.id,next.current)) { histories[drawing.id]=next }
                            }) {Text("Undo")}
                            OutlinedButton(enabled=editable && history.canRedo,onClick={
                                val next=history.redo()
                                save(maps.replace(selected.id,next.current)) { histories[drawing.id]=next }
                            }) {Text("Redo")}
                        }
                        MapStudioCanvas(drawing, persistent = persistedMaps != null, saving = busy, onChange = if (editable) { updated ->
                            val latest = maps.selected(selected.id)
                            if(latest != null && latest.id == updated.id && latest.workspaceId == updated.workspaceId) {
                                val nextHistory=(histories[updated.id] ?: MapEditHistory(latest)).record(latest).record(updated)
                                save(maps.replace(selected.id,updated)) { histories[updated.id]=nextHistory }
                            }
                        } else null)
                    }
                    else Text("Create a map to open the drawing canvas.")
                }
                else Text("This module is planned and is not yet available.")
                OutlinedButton(onClick={page="Home"}) { Text("Return home") }
            }
        }
    }
}

@Composable
private fun WorkspaceMapCatalog(book: WorkspaceBook, workspaceId: String, catalog: MapCatalog,
                                writable: Boolean, persistent: Boolean, onChange: (MapCatalog) -> Unit) {
    var name by remember(workspaceId) { mutableStateOf("") }
    var rename by remember(workspaceId, catalog.selected(workspaceId)?.id) { mutableStateOf("") }
    val selected = catalog.selected(workspaceId)
    fun valid(value: String) = value.isNotBlank() && value.trim().length <= 80 && value.none { it.isISOControl() }
    Text("Workspace maps", style = MaterialTheme.typography.titleLarge)
    Text(if(persistent) "Maps stored locally after confirmed saves." else "Temporary session maps — not saved when the app closes.")
    val documents = catalog.forWorkspace(workspaceId)
    if (documents.isEmpty()) Text("No maps in this workspace.")
    documents.forEach { map ->
        OutlinedButton(onClick = { onChange(catalog.select(workspaceId, map.id)) },
            enabled = writable && selected?.id != map.id, modifier = Modifier.fillMaxWidth()) {
            Text(map.name + if (selected?.id == map.id) " · Selected map" else "")
        }
    }
    OutlinedTextField(value = name, onValueChange = { if (it.length <= 80) name = it },
        label = { Text("New map name") }, singleLine = true, enabled = writable,
        modifier = Modifier.fillMaxWidth())
    Button(onClick = { onChange(catalog.create(book, workspaceId, name)); name = "" },
        enabled = writable && valid(name) && documents.size < 20 && catalog.documents.size < 200) {
        Text("Create map")
    }
    if (selected != null) {
        OutlinedTextField(value = rename, onValueChange = { if (it.length <= 80) rename = it },
            label = { Text("Rename selected map") }, singleLine = true, enabled = writable,
            modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { onChange(catalog.rename(workspaceId, selected.id, rename)); rename = "" },
            enabled = writable && valid(rename)) { Text("Rename map") }
    }
}
