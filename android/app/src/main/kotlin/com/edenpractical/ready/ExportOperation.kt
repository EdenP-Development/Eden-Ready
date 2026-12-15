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
    var saving by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")
        private set
    internal fun begin(reviewed:ReviewedExport):Boolean {
        if(saving)return false
        pending=reviewed
        saving=true
        notice=""
        return true
    }
    internal fun launchFailed() {
        pending=null;saving=false;notice="File picker unavailable."
    }
    internal fun clearNotice(){if(!saving)notice=""}
    internal fun result(uri:Uri?,resolver:ContentResolver,engineering:Boolean) {
        val reviewed=pending
        pending=null
        if(saving && reviewed==null)return // A write is already in flight.
        if(uri==null){saving=false;notice="Export cancelled.";return}
        if(reviewed==null || !engineering) {
            saving=false;notice="Export not written. Prepare and review a new package.";return
        }
        saving=true
        writer.execute {
            val ok=PortableDocumentWriter.write(reviewed,
                {resolver.openOutputStream(uri,"wt")},{resolver.openInputStream(uri)})
            Handler(Looper.getMainLooper()).post {
                notice=if(ok)"Package saved and verified." else "Export not confirmed. The destination may contain an incomplete file."
                saving=false
            }
        }
    }
    private companion object {val writer=Executors.newSingleThreadExecutor()}
}
