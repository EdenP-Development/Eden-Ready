package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Memory-only entry. No rememberSaveable, persistence, clipboard actions or logging.
 * The submit callback takes ownership of the character array and must clear it after use.
 */
@Composable
internal fun PackagePasswordDialog(creating:Boolean,onDismiss:()->Unit,onSubmit:(CharArray)->Unit) {
    var password by remember(creating){mutableStateOf("")}
    var repeated by remember(creating){mutableStateOf("")}
    val supported=password.length in 16..128 && password.all {it in ' '..'~'} && password.any {it!=' '}
    val matches=!creating || password==repeated
    fun clear(){password="";repeated=""}
    fun dismiss(){clear();onDismiss()}
    AlertDialog(onDismissRequest={dismiss()},
        title={Text(if(creating)"Protect preparedness package" else "Unlock preparedness package")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(if(creating)"Choose a long, unique sharing passphrase. Tell your recipient separately from the file. There is no password recovery." else
                    "Enter the exact passphrase provided by the sender. Unlocking does not import or change saved information.")
                Text("Use 16–128 printable English letters, numbers, spaces or symbols. Spaces count; the passphrase is case-sensitive.")
                OutlinedTextField(value=password,onValueChange={if(it.length<=128)password=it},
                    label={Text("Sharing passphrase")},singleLine=true,
                    visualTransformation=PasswordVisualTransformation(),
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),
                    modifier=Modifier.fillMaxWidth())
                if(creating) {
                    OutlinedTextField(value=repeated,onValueChange={if(it.length<=128)repeated=it},
                        label={Text("Repeat passphrase")},singleLine=true,
                        visualTransformation=PasswordVisualTransformation(),
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),
                        modifier=Modifier.fillMaxWidth())
                    if(repeated.isNotEmpty() && !matches)Text("Passphrases do not match.",color=MaterialTheme.colorScheme.error)
                }
                if(password.isNotEmpty() && !supported)Text("Passphrase does not meet the format requirements.",color=MaterialTheme.colorScheme.error)
            }
        },
        confirmButton={TextButton(enabled=supported && matches,onClick={
            val submitted=password.toCharArray()
            clear()
            try {onSubmit(submitted)} catch(e:Exception){submitted.fill('\u0000');throw e}
        }){Text(if(creating)"Protect package" else "Unlock package")}},
        dismissButton={TextButton(onClick={dismiss()}){Text("Cancel")}})
}
