package com.edenpractical.ready

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

enum class ContactMethod { CALL, TEXT, EMAIL }

internal fun contactIntent(contact:PlanContact,method:ContactMethod):Intent? {
    val target=when(method) {
        ContactMethod.CALL -> ContactActionTarget.dial(contact)
        ContactMethod.TEXT -> ContactActionTarget.sms(contact)
        ContactMethod.EMAIL -> ContactActionTarget.email(contact)
    } ?: return null
    val action=if(method==ContactMethod.CALL) Intent.ACTION_DIAL else Intent.ACTION_SENDTO
    return Intent(action,Uri.parse(target))
}

fun openContactAction(context:Context,contact:PlanContact,method:ContactMethod):Boolean {
    val intent=contactIntent(contact,method) ?: return false
    return try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch(_:ActivityNotFoundException) {
        false
    } catch(_:SecurityException) {
        false
    }
}

@Composable
fun ContactActions(contact:PlanContact,launch:((ContactMethod)->Boolean)?=null) {
    val context=LocalContext.current
    var message by remember(contact){mutableStateOf("")}
    SelectionContainer {
        Column {
            if(contact.phone.isNotBlank()) Text("Phone: "+contact.phone)
            if(contact.email.isNotBlank()) Text("Email: "+contact.email)
        }
    }
    val actions=listOf(
        Triple(ContactMethod.CALL,"Call",ContactActionTarget.dial(contact)),
        Triple(ContactMethod.TEXT,"Text",ContactActionTarget.sms(contact)),
        Triple(ContactMethod.EMAIL,"Email",ContactActionTarget.email(contact))
    ).filter {it.third!=null}
    actions.forEach { (method,label,_) ->
        OutlinedButton(onClick={
            val opened=launch?.invoke(method) ?: openContactAction(context,contact,method)
            message=if(opened) "" else "Unable to open the ${label.lowercase()} app. Contact details remain available above."
        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(label)}
    }
    if(contact.phone.isNotBlank() && ContactActionTarget.dial(contact)==null)
        Text("Phone format not supported for direct actions. Use the saved number manually.")
    if(contact.email.isNotBlank() && ContactActionTarget.email(contact)==null)
        Text("Email format not supported for direct actions. Use the saved address manually.")
    if(message.isNotEmpty()) Text(message)
}
