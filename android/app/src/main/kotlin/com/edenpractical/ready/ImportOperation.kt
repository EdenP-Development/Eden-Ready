package com.edenpractical.ready

import android.content.ContentResolver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import java.util.concurrent.Executors

/** Main-thread state; retained across configuration changes, never serialized. */
class ImportOperation internal constructor() {
    internal var reviewed by mutableStateOf<ReviewedImport?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")
        private set
    private var awaitingPicker=false
    private var encryptedSelection=false
    internal var locked by mutableStateOf<LockedDocument?>(null)
        private set
    internal fun unlock(password:CharArray) {
        val selected=locked
        if(busy || selected==null){password.fill('\u0000');return}
        busy=true;notice="Unlocking package"
        reader.execute {
            val result=try {runCatching {selected.unlock(password)}.getOrNull()}
                finally {password.fill('\u0000')}
            Handler(Looper.getMainLooper()).post {
                reviewed=result
                if(result!=null)locked=null
                busy=false
                notice=if(result==null)"Unable to unlock package. Check the passphrase or file." else "Package validated. Review before importing."
            }
        }
    }
    internal fun discardLocked() {
        if(!busy){locked=null;notice="Encrypted selection discarded."}
    }
    internal fun begin(encrypted:Boolean=false):Boolean {
        if(busy)return false
        reviewed=null;locked=null;encryptedSelection=encrypted;notice="";busy=true;awaitingPicker=true
        return true
    }
    internal fun launchFailed() {
        awaitingPicker=false;busy=false;notice="File picker unavailable."
    }
    internal fun result(uri:Uri?,resolver:ContentResolver,engineering:Boolean) {
        if(!awaitingPicker) {
            if(!busy && reviewed==null)notice="Import selection expired. Choose a package again."
            return
        }
        awaitingPicker=false
        if(uri==null){busy=false;notice="Import selection cancelled.";return}
        if(!engineering){busy=false;notice="Test package reading disabled.";return}
        val encrypted=encryptedSelection
        encryptedSelection=false
        reader.execute {
            if(encrypted) {
                val selected=runCatching {LockedDocument.read {resolver.openInputStream(uri)}}.getOrNull()
                Handler(Looper.getMainLooper()).post {
                    locked=selected;busy=false
                    notice=if(selected==null)"Encrypted package unavailable." else "Encrypted file selected. Enter sharing passphrase."
                }
                return@execute
            }
            val result=runCatching {ReviewedImport.read {resolver.openInputStream(uri)}}.getOrNull()
            Handler(Looper.getMainLooper()).post {
                reviewed=result
                notice=if(result==null)"Package unavailable, invalid or unsupported. No saved information changed." else "Package validated. Review before importing."
                busy=false
            }
        }
    }
    internal fun confirm(expected:ReviewedImport,name:String,commit:(ByteArray,String,(Boolean)->Unit)->Unit) {
        if(busy || reviewed!==expected || name.isBlank())return
        busy=true
        reviewed=null
        notice="Importing independent workspace"
        try {
            commit(expected.bytesForImport(),name.trim()) {ok->
                busy=false
                notice=if(ok)"Independent workspace imported." else "Import not confirmed. Check workspace status."
            }
        } catch(_:Exception) {
            busy=false;notice="Import not confirmed. Check workspace status."
        }
    }
    private companion object {val reader=Executors.newSingleThreadExecutor()}
}
