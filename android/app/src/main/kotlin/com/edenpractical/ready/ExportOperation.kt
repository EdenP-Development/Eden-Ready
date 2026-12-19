package com.edenpractical.ready

import android.content.ContentResolver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import com.edenpractical.ready.core.ReviewedExport
import java.util.concurrent.Executors

/** Main-thread state, retained only across configuration changes; never serialized. */
class ExportOperation internal constructor() {
    private var pending:ReviewedExport?=null
    private var pendingEncrypted:EncryptedDocument?=null
    internal var preparedEncrypted by mutableStateOf<EncryptedDocument?>(null)
        private set
    internal fun prepareEncrypted(reviewed:ReviewedExport,password:CharArray) {
        if(saving || preparedEncrypted!=null){password.fill('\u0000');return}
        saving=true;notice="Protecting package"
        writer.execute {
            val prepared=try {runCatching {EncryptedDocument.prepare(reviewed,password)}.getOrNull()}
                finally {password.fill('\u0000')}
            Handler(Looper.getMainLooper()).post {
                preparedEncrypted=prepared
                saving=false
                notice=if(prepared!=null)"Encrypted package ready. Choose a destination." else "Package protection failed. No file written."
            }
        }
    }
    internal fun discardEncrypted() {
        if(!saving){preparedEncrypted=null;notice="Encrypted export discarded."}
    }
    internal fun beginEncrypted():Boolean {
        val prepared=preparedEncrypted ?: return false
        if(saving)return false
        preparedEncrypted=null
        pendingEncrypted=prepared
        saving=true;notice=""
        return true
    }
    var saving by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")
        private set
    internal fun begin(reviewed:ReviewedExport):Boolean {
        if(saving || preparedEncrypted!=null)return false
        pending=reviewed
        saving=true
        notice=""
        return true
    }
    internal fun launchFailed() {
        pending=null;pendingEncrypted=null;saving=false;notice="File picker unavailable."
    }
    internal fun clearNotice(){if(!saving)notice=""}
    internal fun result(uri:Uri?,resolver:ContentResolver,engineering:Boolean) {
        val reviewed=pending
        val encrypted=pendingEncrypted
        pending=null;pendingEncrypted=null
        if(saving && reviewed==null && encrypted==null)return // A write is already in flight.
        if(uri==null){saving=false;notice="Export cancelled.";return}
        if((reviewed==null && encrypted==null) || !engineering) {
            saving=false;notice="Export not written. Prepare and review a new package.";return
        }
        saving=true
        writer.execute {
            val ok=if(encrypted!=null)encrypted.write(
                {resolver.openOutputStream(uri,"wt")},{resolver.openInputStream(uri)})
            else PortableDocumentWriter.write(requireNotNull(reviewed),
                {resolver.openOutputStream(uri,"wt")},{resolver.openInputStream(uri)})
            Handler(Looper.getMainLooper()).post {
                notice=if(ok)"Package saved and verified." else "Export not confirmed. The destination may contain an incomplete file."
                saving=false
            }
        }
    }
    private companion object {val writer=Executors.newSingleThreadExecutor()}
}
