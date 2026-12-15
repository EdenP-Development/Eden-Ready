package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.edenpractical.ready.core.*

@Composable
private fun LinkChoice(label:String,id:String?,choices:List<Pair<String,String>>,enabled:Boolean,onSelect:(String?)->Unit) {
    var open by remember {mutableStateOf(false)}
    Text(label)
    Box {
        OutlinedButton(onClick={open=true},enabled=enabled,modifier=Modifier.fillMaxWidth().semantics {contentDescription=label}) {
            Text(if(id==null) "Not linked" else choices.firstOrNull {it.first==id}?.second ?: "Linked item unavailable")
        }
        DropdownMenu(expanded=open,onDismissRequest={open=false}) {
            DropdownMenuItem(text={Text("Not linked")},onClick={open=false;onSelect(null)})
            choices.forEach { (key,name) ->
                DropdownMenuItem(text={Text(name)},onClick={open=false;onSelect(key)})
            }
        }
    }
}

@Composable
fun PlanLinksEditor(plan:EmergencyPlan,locations:LocationDirectory,maps:MapCatalog,
                    locationAvailable:Boolean,mapAvailable:Boolean,writable:Boolean,onSave:(EmergencyPlan)->Unit) {
    HorizontalDivider()
    Text("Linked locations and map",style=MaterialTheme.typography.titleMedium)
    Text("Choose saved resources from this workspace. Review destinations and routes before relying on them.")
    var draft by remember(plan.id,plan.links){mutableStateOf(plan.links)}
    val locationChoices=locations.forWorkspace(plan.workspaceId).map {it.id to it.name}
    val mapChoices=maps.forWorkspace(plan.workspaceId).map {it.id to it.name}
    if(!locationAvailable) Text("Location directory unavailable. Existing references retained.")
    if(!mapAvailable) Text("Map directory unavailable. Existing references retained.")
    LinkChoice("Primary saved location",draft.primaryLocationId,locationChoices,writable && locationAvailable) {
        draft=draft.copy(primaryLocationId=it)
    }
    LinkChoice("Alternate saved location",draft.alternateLocationId,locationChoices,writable && locationAvailable) {
        draft=draft.copy(alternateLocationId=it)
    }
    LinkChoice("Associated map",draft.mapId,mapChoices,writable && mapAvailable) {
        draft=draft.copy(mapId=it)
    }
    val candidate=runCatching {plan.withLinks(draft,locations,maps)}.getOrNull()
    if(candidate==null) Text("A linked resource is unavailable. Restore it or remove its reference before saving changes.")
    Button(onClick={candidate?.let(onSave)},enabled=writable && candidate!=null && draft!=plan.links) {
        Text("Save linked resources")
    }
}
