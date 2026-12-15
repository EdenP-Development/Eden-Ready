package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.edenpractical.ready.core.*

@Composable
fun PlanAssemblyEditor(plan:EmergencyPlan,writable:Boolean,onSave:(EmergencyPlan)->Unit) {
    val saved=plan.assembly
    var primary by remember(plan.id,saved){mutableStateOf(saved.primary)}
    var alternate by remember(plan.id,saved){mutableStateOf(saved.alternate)}
    var coordinator by remember(plan.id,saved){mutableStateOf(saved.coordinator)}
    var procedure by remember(plan.id,saved){mutableStateOf(saved.procedure)}
    HorizontalDivider()
    Text("Assembly and accountability",style=MaterialTheme.typography.titleMedium)
    Text("Optional meeting locations and accountability instructions. Verify suitability for your situation before use.")
    OutlinedTextField(value=primary,onValueChange={if(it.length<=2000)primary=it},
        label={Text("Primary assembly location")},enabled=writable,minLines=2,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=alternate,onValueChange={if(it.length<=2000)alternate=it},
        label={Text("Alternate assembly location")},enabled=writable,minLines=2,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=coordinator,onValueChange={if(it.length<=160)coordinator=it},
        label={Text("Accountability coordinator")},enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=procedure,onValueChange={if(it.length<=4000)procedure=it},
        label={Text("Accountability procedure")},enabled=writable,minLines=3,modifier=Modifier.fillMaxWidth())
    val draft=remember(primary,alternate,coordinator,procedure) {
        runCatching {PlanAssembly(primary,alternate,coordinator,procedure)}.getOrNull()
    }
    Button(onClick={draft?.let {onSave(plan.withAssembly(it))}},
        enabled=writable && draft!=null && draft!=saved){Text("Save assembly details")}
}
