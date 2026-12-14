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
                    onCreate: (String, WorkspaceCategory) -> Unit, onSelect: (String) -> Unit) {
    var page by rememberSaveable { mutableStateOf("Home") }
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(WorkspaceCategory.RESIDENCE.name) }
    BackHandler(page != "Home") { page = "Home" }
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("Home","Plans","Maps","Library").forEach { tab ->
                NavigationBarItem(selected = page == tab, onClick = { page = tab },
                    icon = { Text(tab.take(1)) }, label = { Text(tab) })
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            .verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Eden Ready", style = MaterialTheme.typography.headlineMedium)
            Text("Engineering preview — synthetic workspaces only")
            Text(status)
            val selected = book.entries.firstOrNull { it.id == book.selectedId }
            if(page == "Home") {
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
            } else {
                Text(page,style=MaterialTheme.typography.titleLarge)
                Text(selected?.name ?: "Select a workspace from Home.")
                if(page=="Maps" && selected!=null) MapStudioPreview(selected.id)
                else Text("This module is planned and is not yet available.")
                OutlinedButton(onClick={page="Home"}) { Text("Return home") }
            }
        }
    }
}
