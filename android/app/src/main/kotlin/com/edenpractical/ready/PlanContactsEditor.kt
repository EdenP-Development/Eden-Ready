package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

@Composable
fun PlanContactsEditor(plan:EmergencyPlan,writable:Boolean,onSave:(EmergencyPlan,()->Unit)->Unit) {
    var newName by remember(plan.id){mutableStateOf("")}
    var expanded by remember(plan.id){mutableStateOf<String?>(null)}
    var pendingRemoval by remember(plan.id){mutableStateOf<String?>(null)}
    HorizontalDivider()
    Text("People and responsibilities",style=MaterialTheme.typography.titleMedium)
    Text("Optional, manually entered contacts. Review contact details and responsibilities regularly.")
    if(plan.contacts.isEmpty()) Text("No contacts in this plan.")
    plan.contacts.forEach { contact ->
        key(contact.id) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(contact.name,style=MaterialTheme.typography.titleSmall)
                    if(contact.role.isNotBlank()) Text(contact.role)
                    if(contact.responsibility.isNotBlank()) Text(contact.responsibility,maxLines=2)
                    ContactActions(contact)
                    TextButton(onClick={expanded=if(expanded==contact.id)null else contact.id}) {
                        Text(if(expanded==contact.id) "Close contact" else "Edit contact")
                    }
                    if(expanded==contact.id) {
                        var name by remember(contact){mutableStateOf(contact.name)}
                        var role by remember(contact){mutableStateOf(contact.role)}
                        var phone by remember(contact){mutableStateOf(contact.phone)}
                        var email by remember(contact){mutableStateOf(contact.email)}
                        var duty by remember(contact){mutableStateOf(contact.responsibility)}
                        var backup by remember(contact){mutableStateOf(contact.backup)}
                        var notes by remember(contact){mutableStateOf(contact.notes)}
                        @Composable fun Field(value:String,label:String,max:Int,multiline:Boolean=false,change:(String)->Unit) {
                            OutlinedTextField(value=value,onValueChange={if(it.length<=max)change(it)},
                                label={Text(label)},enabled=writable,singleLine=!multiline,
                                modifier=Modifier.fillMaxWidth())
                        }
                        Field(name,"Contact name",100){name=it}
                        Field(role,"Role or relationship",160){role=it}
                        Field(phone,"Contact phone",160){phone=it}
                        Field(email,"Contact email",254){email=it}
                        Field(duty,"Assigned responsibility",2000,true){duty=it}
                        Field(backup,"Backup person",160){backup=it}
                        Field(notes,"Contact notes",2000,true){notes=it}
                        val updated=runCatching {contact.copy(name=name.trim(),role=role,phone=phone,responsibility=duty,backup=backup,notes=notes,email=email.trim())}.getOrNull()
                        Button(onClick={updated?.let {onSave(plan.replaceContact(it)) {expanded=null}}},
                            enabled=writable && updated!=null && updated!=contact){Text("Save contact")}
                        OutlinedButton(onClick={pendingRemoval=contact.id},enabled=writable){Text("Remove contact")}
                    }
                }
            }
        }
    }
    OutlinedTextField(value=newName,onValueChange={if(it.length<=100)newName=it},
        label={Text("New contact name")},enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
    val candidate=remember(plan,newName){runCatching {plan.addContact(newName)}.getOrNull()}
    Button(onClick={candidate?.let {next->onSave(next){newName="";expanded=next.contacts.last().id}}},
        enabled=writable && candidate!=null){Text("Add contact")}
    val removing=plan.contacts.firstOrNull {it.id==pendingRemoval}
    if(removing!=null) AlertDialog(
        onDismissRequest={pendingRemoval=null},
        title={Text("Remove contact?")},
        text={Text("Remove ${removing.name} from this plan?")},
        confirmButton={TextButton(onClick={onSave(plan.removeContact(removing.id)){pendingRemoval=null;expanded=null}},enabled=writable){Text("Remove")}},
        dismissButton={TextButton(onClick={pendingRemoval=null}){Text("Cancel")}})
}
