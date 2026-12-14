package com.edenpractical.ready

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import com.edenpractical.ready.core.*
import java.io.File
import java.util.concurrent.Executors

private object WorkspaceOwner {
    val worker=Executors.newSingleThreadExecutor()
    private var store: LocalStore<WorkspaceBook>?=null
    fun get(dir: File): LocalStore<WorkspaceBook> = store ?: LocalStore(
        AtomicRecordBackend(File(dir,"workspaces.record")),1,WorkspaceCodec,
        {WorkspaceBook()},{it.valid()}).also {store=it}
}
class MainActivity : ComponentActivity() {
    private var book by mutableStateOf(WorkspaceBook())
    private var busy by mutableStateOf(true)
    private var writable by mutableStateOf(false)
    private var active by mutableStateOf(false)
    private var status by mutableStateOf("Loading workspaces")
    private val main=Handler(Looper.getMainLooper())
    private val foreground=ForegroundGate()
    internal fun foregroundLease(): Long?=foreground.current()
    internal fun acceptsForegroundLease(lease: Long): Boolean=foreground.accepts(lease)
    override fun onResume(){super.onResume();active=foreground.enter()!=null}
    override fun onPause(){foreground.leave();active=false;super.onPause()}
    override fun onDestroy(){foreground.close();super.onDestroy()}
    private fun load(){
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            val result=WorkspaceOwner.get(dir).read()
            main.post { if(!isDestroyed){
                writable=result.status in setOf(ReadStatus.EMPTY,ReadStatus.OK)
                if(writable) book=result.value
                busy=false
                status=if(writable) "Workspaces ready" else "Workspace record unavailable. Original preserved; editing disabled."
            } }
        }
    }
    private fun change(operation:(WorkspaceBook)->WorkspaceBook){
        if(busy||!writable||!active)return
        busy=true;status="Saving workspace"
        val dir=filesDir
        WorkspaceOwner.worker.execute {
            val store=WorkspaceOwner.get(dir)
            val before=store.read()
            val next=if(before.status in setOf(ReadStatus.OK,ReadStatus.EMPTY)) runCatching {operation(before.value)}.getOrNull() else null
            val result=if(next!=null) store.write(next) else WriteStatus.INVALID
            val after=store.read()
            main.post { if(!isDestroyed){
                if(after.status in setOf(ReadStatus.OK,ReadStatus.EMPTY)) book=after.value
                writable=after.status in setOf(ReadStatus.OK,ReadStatus.EMPTY) && result in setOf(WriteStatus.OK,WriteStatus.INVALID)
                busy=false
                status=if(result==WriteStatus.OK && after.status==ReadStatus.OK && after.value==next) "Workspace saved" else "Workspace change not confirmed."
            } }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState);enableEdgeToEdge();load()
        setContent { MaterialTheme {
            WorkspaceScreen(book,busy,writable&&active,status,
                onCreate={name,category->change {it.add(name,category)}},
                onSelect={id->change {it.select(id)}})
        } }
    }
}
