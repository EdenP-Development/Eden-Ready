package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.content.pm.ApplicationInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*
import java.time.Instant
import java.util.UUID

@Composable
internal fun PortableExportPreview(book:WorkspaceBook,workspaceId:String,plans:PlanCatalog,maps:MapCatalog,
                                  locations:LocationDirectory,enabled:Boolean) {
    var scope by remember(workspaceId) {mutableStateOf(PortableEnvelope.Scope.SELECTED_PLANS)}
    var chosen by remember(workspaceId) {mutableStateOf(emptySet<String>())}
    var source by remember(workspaceId) {mutableStateOf("")}
    var revision by remember(workspaceId) {mutableStateOf("")}
    var preview by remember(workspaceId,book,plans,maps,locations,enabled) {mutableStateOf<ReviewedExport?>(null)}
    var error by remember(workspaceId) {mutableStateOf("")}
    val context=LocalContext.current
    val engineering=(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)!=0 &&
        context.packageName=="com.edenpractical.ready.debug"
    val coroutine=rememberCoroutineScope()
    var pending by remember {mutableStateOf<ReviewedExport?>(null)}
    var saving by remember {mutableStateOf(false)}
    var saveNotice by remember(workspaceId) {mutableStateOf("")}
    var confirm by remember {mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri->
        val reviewed=pending
        pending=null
        if(uri==null) {saveNotice="Export cancelled.";saving=false}
        else if(reviewed==null || !engineering) {saveNotice="Export not written. Prepare and review a new package.";saving=false}
        else {
            saving=true
            coroutine.launch {
                val ok=withContext(Dispatchers.IO) {
                    runCatching {
                        val expected=reviewed.bytesForSave()
                        requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {it.write(expected)}
                        requireNotNull(context.contentResolver.openInputStream(uri)).use {input->
                            val buffer=ByteArray(expected.size+1)
                            var count=0
                            while(count<buffer.size) {
                                val n=input.read(buffer,count,buffer.size-count)
                                if(n<0)break
                                require(n>0)
                                count+=n
                            }
                            val actual=buffer.copyOf(count)
                            require(actual.contentEquals(expected))
                        }
                    }.isSuccess
                }
                saveNotice=if(ok)"Package saved and verified." else "Export not confirmed. The destination may contain an incomplete file."
                saving=false
            }
        }
    }
    fun invalidate(){preview=null;error="";confirm=false;saveNotice=""}
    if(saveNotice.isNotEmpty())Text(saveNotice)
    Text("Preparedness package",style=MaterialTheme.typography.titleLarge)
    Text("Choose what to include. Previewing does not change saved records.")
    if(!enabled) {
        Text("Saved records unavailable. Export preview disabled.")
        return
    }
    PortableEnvelope.Scope.entries.forEach {option->
        Row {
            RadioButton(selected=scope==option,onClick={scope=option;invalidate()})
            TextButton(onClick={scope=option;invalidate()}) {
                Text(if(option==PortableEnvelope.Scope.SELECTED_PLANS) "Selected emergency plans" else "Entire workspace")
            }
        }
    }
    val available=plans.forWorkspace(workspaceId)
    if(scope==PortableEnvelope.Scope.SELECTED_PLANS) {
        if(available.isEmpty())Text("No saved plans in this workspace.")
        available.forEach {p->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(value=p.id in chosen,role=Role.Checkbox,onValueChange={checked->
                chosen=if(checked)chosen+p.id else chosen-p.id;invalidate()
            })) {
                Checkbox(checked=p.id in chosen,onCheckedChange=null)
                Text(p.title,modifier=Modifier.padding(start=12.dp,top=12.dp,bottom=12.dp))
            }
        }
    }
    OutlinedTextField(value=source,onValueChange={if(it.length<=160 && it.none(Char::isISOControl)){source=it;invalidate()}},
        label={Text("Prepared by (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=revision,onValueChange={if(it.length<=80 && it.none(Char::isISOControl)){revision=it;invalidate()}},
        label={Text("Revision (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Button(onClick={
        invalidate()
        val result=runCatching {
            val metadata=PortableEnvelope.Metadata(Instant.now(),scope,source,revision)
            val pkg=PortablePackageBuilder.build(UUID.randomUUID().toString(),metadata,workspaceId,book,plans,maps,locations,
                if(scope==PortableEnvelope.Scope.SELECTED_PLANS)chosen else emptySet())
            ReviewedExport.prepare(pkg)
        }
        preview=result.getOrNull()
        if(preview==null)error="Unable to prepare package. Review selected plans and linked resources."
    },enabled=scope==PortableEnvelope.Scope.WORKSPACE || (chosen.isNotEmpty() && chosen.all {id->available.any {it.id==id}}),
        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Preview package")}
    if(error.isNotEmpty())Text(error)
    preview?.let {reviewed->
        val p=remember(reviewed){reviewed.preview}
        val s=p.snapshot
        HorizontalDivider()
        Text("Included information",style=MaterialTheme.typography.titleMedium)
        Text("Workspace: "+s.book.entries.single().name)
        Text("Created: "+p.metadata.createdUtc.toString())
        Text("Package size: "+reviewed.byteCount+" bytes")
        if(p.metadata.sourceLabel.isNotEmpty())Text("Prepared by: "+p.metadata.sourceLabel)
        if(p.metadata.revision.isNotEmpty())Text("Revision: "+p.metadata.revision)
        Text("Plans: "+s.plans.plans.size)
        s.plans.plans.forEach {Text(it.title)}
        Text("Contacts: "+s.plans.plans.sumOf {it.contacts.size})
        Text("Maps: "+s.maps.documents.size)
        s.maps.documents.forEach {Text(it.name)}
        Text("Locations: "+s.locations.locations.size)
        s.locations.locations.forEach {Text(it.name)}
        Text("Packages may contain private addresses, phone numbers, email, notes, layouts and emergency instructions.")
        Text("Shared copies cannot be remotely recalled.")
        if(engineering) {
            Text("Engineering export only. Unencrypted file — synthetic information only.")
            Button(onClick={confirm=true},enabled=!saving && pending==null,
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Save test package")}
            if(confirm) AlertDialog(onDismissRequest={confirm=false},
                title={Text("Save unencrypted test package?")},
                text={Text("Anyone with access to this file can read its contents. Choose a trusted local destination; the system picker may also offer cloud providers. Use synthetic information only.")},
                confirmButton={TextButton(onClick={
                    confirm=false
                    pending=reviewed
                    saving=true
                    try {picker.launch("EdenReady-"+p.packageId.take(8)+".edenready")}
                    catch(_:Exception){pending=null;saving=false;saveNotice="File picker unavailable."}
                }){Text("Choose destination")}},
                dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
        } else Text("File export is disabled until production privacy protection is ready.")
    }
}
