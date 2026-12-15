package com.edenpractical.ready

import android.content.pm.ApplicationInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PortableImportPreview(canImport:Boolean=false,onImportCopy:((ByteArray,String,(Boolean)->Unit)->Unit)?=null) {
    val context=LocalContext.current
    val engineering=(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)!=0 &&
        context.packageName=="com.edenpractical.ready.debug"
    val scope=rememberCoroutineScope()
    var reviewed by remember {mutableStateOf<ReviewedImport?>(null)}
    var busy by remember {mutableStateOf(false)}
    var notice by remember {mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        reviewed=null
        if(uri==null) {busy=false;notice="Import selection cancelled."}
        else if(!engineering) {busy=false;notice="Test package reading disabled."}
        else {
            busy=true
            scope.launch {
                val result=withContext(Dispatchers.IO) {
                    runCatching {ReviewedImport.read {context.contentResolver.openInputStream(uri)}}
                }
                reviewed=result.getOrNull()
                notice=if(reviewed==null)"Package unavailable, invalid or unsupported. No saved information changed." else "Package validated. Review before importing."
                busy=false
            }
        }
    }
    Text("Open preparedness package",style=MaterialTheme.typography.titleLarge)
    Text("Review a received package without changing existing workspaces.")
    if(!engineering) {Text("Import disabled until production privacy protection is ready.");return}
    Text("Engineering preview — synthetic packages only. Package integrity does not establish sender authenticity.")
    Button(enabled=!busy,onClick={
        reviewed=null;notice="";busy=true
        try {picker.launch(arrayOf("application/octet-stream","application/*"))}
        catch(_:Exception){busy=false;notice="File picker unavailable."}
    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Choose test package")}
    if(busy)Text("Reading package")
    if(notice.isNotEmpty())Text(notice)
    reviewed?.let {r->
        val p=remember(r){r.preview}
        val s=p.snapshot
        HorizontalDivider()
        Text("Received information",style=MaterialTheme.typography.titleMedium)
        Text("Workspace: "+s.book.entries.single().name)
        Text("Created: "+p.metadata.createdUtc)
        Text("Scope: "+if(p.metadata.scope==com.edenpractical.ready.core.PortableEnvelope.Scope.WORKSPACE)"Entire workspace" else "Selected emergency plans")
        if(p.metadata.sourceLabel.isNotEmpty())Text("Prepared by (unverified): "+p.metadata.sourceLabel)
        if(p.metadata.revision.isNotEmpty())Text("Revision: "+p.metadata.revision)
        Text("Package size: "+r.byteCount+" bytes")
        Text("Plans: "+s.plans.plans.size)
        s.plans.plans.forEach {Text(it.title)}
        Text("Contacts: "+s.plans.plans.sumOf {it.contacts.size})
        Text("Maps: "+s.maps.documents.size)
        s.maps.documents.forEach {Text(it.name)}
        Text("Locations: "+s.locations.locations.size)
        s.locations.locations.forEach {Text(it.name)}
        Text("No links, contact actions or map applications are opened automatically.")
        var name by remember(r){mutableStateOf(s.book.entries.single().name)}
        var confirm by remember(r){mutableStateOf(false)}
        OutlinedTextField(value=name,onValueChange={if(it.length<=80 && it.none(Char::isISOControl))name=it},
            label={Text("New workspace name")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
        Text("Creates a separate copy. Existing workspaces are not replaced. Importing again creates another copy.")
        Button(enabled=canImport && onImportCopy!=null && !busy && name.isNotBlank(),onClick={confirm=true},
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Import as independent workspace")}
        if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Import independent workspace?")},
            text={Text("Create a new workspace named "+name+" using the reviewed synthetic package? Existing workspaces will not be overwritten.")},
            confirmButton={TextButton(enabled=canImport && !busy,onClick={
                confirm=false;busy=true
                onImportCopy?.invoke(r.bytesForImport(),name.trim()){ok->
                    busy=false
                    reviewed=null
                    notice=if(ok)"Independent workspace imported." else "Import not confirmed. Check workspace status."
                }
            }){Text("Confirm import")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
        if(!canImport || onImportCopy==null)Text("Persistent import currently unavailable.")
    }
}
