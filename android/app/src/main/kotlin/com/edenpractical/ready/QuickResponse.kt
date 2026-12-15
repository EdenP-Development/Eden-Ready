package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

@Composable
private fun ResponseLocation(label:String,linkedId:String?,location:SavedLocation?) {
    if(linkedId==null) return
    val context=LocalContext.current
    var feedback by remember(location){mutableStateOf("")}
    Text(label,style=MaterialTheme.typography.titleMedium)
    if(location==null) Text("Linked location unavailable. Review your saved plan.")
    else {
        SelectionContainer {
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(location.name,style=MaterialTheme.typography.titleLarge)
                if(location.address.isNotBlank()) Text(location.address)
                location.coordinates?.let {Text("${it.latitude}, ${it.longitude}")}
                if(location.notes.isNotBlank()) Text(location.notes)
            }
        }
        if(location.canOpenMap) OutlinedButton(onClick={
            feedback=if(openSavedLocation(context,location)==MapLaunchResult.OPENED) ""
                else "Map app unavailable. Use the saved location details above."
        },modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text("Open in Maps")}
        if(feedback.isNotEmpty()) Text(feedback)
    }
}

@Composable
fun QuickResponsePlan(plan:EmergencyPlan,locations:LocationDirectory,maps:MapCatalog,
                      locationAvailable:Boolean,mapAvailable:Boolean) {
    Text(plan.title,style=MaterialTheme.typography.headlineSmall)
    if(plan.hazard.isNotBlank()) Text(plan.hazard)
    Text("Saved plan • read only. Suitability is not verified.")
    Text("Plan instructions",style=MaterialTheme.typography.titleLarge)
    SelectionContainer {Text(plan.notes.ifBlank {"No instructions saved."})}
    HorizontalDivider()
    Text("Assembly and accountability",style=MaterialTheme.typography.titleLarge)
    if(plan.assembly.primary.isNotBlank()) Text("Primary: "+plan.assembly.primary)
    if(plan.assembly.alternate.isNotBlank()) Text("Alternate: "+plan.assembly.alternate)
    if(plan.assembly.coordinator.isNotBlank()) Text("Coordinator: "+plan.assembly.coordinator)
    if(plan.assembly.procedure.isNotBlank()) Text(plan.assembly.procedure)
    if(plan.assembly==PlanAssembly()) Text("No assembly instructions saved.")
    if(!locationAvailable) Text("Saved location directory unavailable.")
    ResponseLocation("Primary location",plan.links.primaryLocationId,
        if(locationAvailable) plan.resolvePrimary(locations) else null)
    ResponseLocation("Alternate location",plan.links.alternateLocationId,
        if(locationAvailable) plan.resolveAlternate(locations) else null)
    HorizontalDivider()
    Text("Emergency map",style=MaterialTheme.typography.titleLarge)
    val drawing=if(mapAvailable) plan.resolveMap(maps) else null
    if(drawing!=null) MapStudioCanvas(drawing,persistent=true,saving=false,onChange=null)
    else Text(if(plan.links.mapId==null) "No map linked." else "Linked map unavailable.")
    HorizontalDivider()
    Text("Contacts",style=MaterialTheme.typography.titleLarge)
    if(plan.contacts.isEmpty()) Text("No contacts saved.")
    plan.contacts.forEach {contact ->
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(contact.name,style=MaterialTheme.typography.titleMedium)
                if(contact.role.isNotBlank()) Text(contact.role)
                if(contact.responsibility.isNotBlank()) Text(contact.responsibility)
                ContactActions(contact)
                if(contact.backup.isNotBlank()) Text("Backup: "+contact.backup)
                if(contact.notes.isNotBlank()) Text(contact.notes)
            }
        }
    }
    HorizontalDivider()
    Text("Fallback arrangements",style=MaterialTheme.typography.titleLarge)
    val arrangements=plan.arrangements.filter {it.instructions.isNotBlank()}.sortedBy {it.tier.ordinal}
    if(arrangements.isEmpty()) Text("No fallback arrangements saved.")
    arrangements.forEach {
        Text(it.tier.name.lowercase().replaceFirstChar {c->c.uppercase()},style=MaterialTheme.typography.titleMedium)
        Text(it.instructions)
    }
}
