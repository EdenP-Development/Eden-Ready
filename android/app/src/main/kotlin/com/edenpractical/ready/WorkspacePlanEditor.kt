package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

@Composable
fun WorkspacePlanEditor(book:WorkspaceBook, workspaceId:String,catalog:PlanCatalog,
                        writable:Boolean,persistent:Boolean,onChange:(PlanCatalog,()->Unit)->Unit) {
    var newTitle by remember(workspaceId) {mutableStateOf("")}
    val selected=catalog.selected(workspaceId)
    val items=catalog.forWorkspace(workspaceId)
    fun validTitle(s:String)=s.isNotBlank() && s.trim().length<=80 && s.none {it.isISOControl()}
    Text("Emergency plans",style=MaterialTheme.typography.titleLarge)
    Text(if(persistent) "Plans stored locally after confirmed saves." else "Temporary session plans — not saved when the app closes.")
    if(items.isEmpty()) Text("No plans in this workspace.")
    items.forEach { p ->
        OutlinedButton(onClick={onChange(catalog.select(workspaceId,p.id)) {}},
            enabled=writable && selected?.id!=p.id,modifier=Modifier.fillMaxWidth()) {
            Text(p.title+if(selected?.id==p.id) " · Selected plan" else "")
        }
    }
    OutlinedTextField(value=newTitle,onValueChange={if(it.length<=80)newTitle=it},label={Text("New plan title")},
        singleLine=true,enabled=writable,modifier=Modifier.fillMaxWidth())
    Button(onClick={onChange(catalog.create(book,workspaceId,newTitle)){newTitle=""}},
        enabled=writable && validTitle(newTitle) && items.size<20 && catalog.plans.size<200){Text("Create plan")}
    if(selected!=null) {
        var title by remember(selected.id,selected.title){mutableStateOf(selected.title)}
        var hazard by remember(selected.id,selected.hazard){mutableStateOf(selected.hazard)}
        var notes by remember(selected.id,selected.notes){mutableStateOf(selected.notes)}
        Text("Plan details",style=MaterialTheme.typography.titleMedium)
        Text("User-authored draft. Review suitability before use.")
        OutlinedTextField(value=title,onValueChange={if(it.length<=80)title=it},label={Text("Plan title")},
            enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(value=hazard,onValueChange={if(it.length<=100)hazard=it},label={Text("Hazard or situation")},
            enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(value=notes,onValueChange={if(it.length<=8000)notes=it},label={Text("Plan notes")},
            enabled=writable,minLines=3,modifier=Modifier.fillMaxWidth())
        val candidate=remember(selected,title,hazard,notes) {runCatching {selected.edit(title,hazard,notes)}.getOrNull()}
        Button(onClick={candidate?.let {onChange(catalog.replace(workspaceId,it)) {}}},
            enabled=writable && candidate!=null && validTitle(title) &&
                (title.trim()!=selected.title || hazard.trim()!=selected.hazard || notes!=selected.notes)) {Text("Save plan details")}
    }
}
