package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickResponsePlan(plan:EmergencyPlan,locations:LocationDirectory,maps:MapCatalog,
                      locationAvailable:Boolean,mapAvailable:Boolean) {
    val sections=remember(plan.id){List(6){BringIntoViewRequester()}}
    val menu=remember(plan.id){BringIntoViewRequester()}
    val scope=rememberCoroutineScope()
    @Composable fun ReturnToShortcuts() {
        OutlinedButton(onClick={scope.launch {menu.bringIntoView()}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Back to shortcuts")}
    }
    Text(plan.title,style=MaterialTheme.typography.headlineSmall)
    if(plan.hazard.isNotBlank()) Text(plan.hazard)
    Text("Saved plan • read only. Suitability is not verified.")
    Text("Jump to",modifier=Modifier.bringIntoViewRequester(menu),style=MaterialTheme.typography.titleMedium)
    val labelsPerRow=if(LocalDensity.current.fontScale>=1.5f) 1 else 2
    listOf("Instructions","Accountability","Locations","Map","Contacts","Fallbacks").chunked(labelsPerRow).forEachIndexed {rowIndex,labels ->
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed {columnIndex,label ->
                OutlinedButton(onClick={scope.launch {sections[rowIndex*labelsPerRow+columnIndex].bringIntoView()}},
                    modifier=Modifier.weight(1f).heightIn(min=56.dp)) {Text(label)}
            }
        }
    }
    Text("Plan instructions",modifier=Modifier.bringIntoViewRequester(sections[0]),style=MaterialTheme.typography.titleLarge)
    SelectionContainer {Text(plan.notes.ifBlank {"No instructions saved."})}
    ReturnToShortcuts()
    HorizontalDivider()
    Text("Assembly and accountability",modifier=Modifier.bringIntoViewRequester(sections[1]),style=MaterialTheme.typography.titleLarge)
    if(plan.assembly.primary.isNotBlank()) Text("Primary: "+plan.assembly.primary)
    if(plan.assembly.alternate.isNotBlank()) Text("Alternate: "+plan.assembly.alternate)
    if(plan.assembly.coordinator.isNotBlank()) Text("Coordinator: "+plan.assembly.coordinator)
    if(plan.assembly.procedure.isNotBlank()) Text(plan.assembly.procedure)
    if(plan.assembly==PlanAssembly()) Text("No assembly instructions saved.")
    ReturnToShortcuts()
    Text("Saved destinations",modifier=Modifier.bringIntoViewRequester(sections[2]),style=MaterialTheme.typography.titleLarge)
    if(plan.links.primaryLocationId==null && plan.links.alternateLocationId==null) Text("No destinations linked.")
    if(!locationAvailable) Text("Saved location directory unavailable.")
    ResponseLocation("Primary location",plan.links.primaryLocationId,
        if(locationAvailable) plan.resolvePrimary(locations) else null)
    ResponseLocation("Alternate location",plan.links.alternateLocationId,
        if(locationAvailable) plan.resolveAlternate(locations) else null)
    ReturnToShortcuts()
    HorizontalDivider()
    Text("Emergency map",modifier=Modifier.bringIntoViewRequester(sections[3]),style=MaterialTheme.typography.titleLarge)
    val drawing=if(mapAvailable) plan.resolveMap(maps) else null
    if(drawing!=null) MapStudioCanvas(drawing,persistent=true,saving=false,onChange=null)
    else Text(if(plan.links.mapId==null) "No map linked." else "Linked map unavailable.")
    ReturnToShortcuts()
    HorizontalDivider()
    Text("Emergency contacts",modifier=Modifier.bringIntoViewRequester(sections[4]),style=MaterialTheme.typography.titleLarge)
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
    ReturnToShortcuts()
    HorizontalDivider()
    Text("Fallback arrangements",modifier=Modifier.bringIntoViewRequester(sections[5]),style=MaterialTheme.typography.titleLarge)
    val arrangements=plan.arrangements.filter {it.instructions.isNotBlank()}.sortedBy {it.tier.ordinal}
    if(arrangements.isEmpty()) Text("No fallback arrangements saved.")
    arrangements.forEach {
        Text(it.tier.name.lowercase().replaceFirstChar {c->c.uppercase()},style=MaterialTheme.typography.titleMedium)
        Text(it.instructions)
    }
    ReturnToShortcuts()
}
