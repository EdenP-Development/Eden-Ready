package com.edenpractical.ready

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*
import java.io.File
import java.util.concurrent.Executors

// One process-wide owner and serial I/O queue for the demonstration record.
// Activity recreation does not cancel an already accepted write.
private object ProgressOwner {
    val worker = Executors.newSingleThreadExecutor()
    private var store: LocalStore<Counter>? = null
    private var preferences: LocalStore<Preferences>? = null
    fun prefs(directory: File): LocalStore<Preferences> = preferences ?: LocalStore(
        AtomicRecordBackend(File(directory, "preferences.record")), 1, PreferencesCodec,
        { Preferences() }, { true }).also { preferences = it }
    fun get(directory: File): LocalStore<Counter> {
        return store ?: LocalStore(AtomicRecordBackend(File(directory, "progress.record")),
            1, CounterCodec, { Counter() }, { it.value >= 0 }).also { store = it }
    }
}

class MainActivity : ComponentActivity() {
    private var count by mutableIntStateOf(0)
    private var busy by mutableStateOf(true)
    private var writable by mutableStateOf(false)
    private var message by mutableIntStateOf(R.string.loading)
    private val main = Handler(Looper.getMainLooper())
    private val foreground = ForegroundGate()
    private var active by mutableStateOf(false)
    // UI-thread observation of the real lifecycle gate, including while Compose is paused.
    internal fun foregroundLease(): Long? = foreground.current()
    internal fun acceptsForegroundLease(lease: Long): Boolean = foreground.accepts(lease)
    private var reduceMotion by mutableStateOf(false)
    private var prefsBusy by mutableStateOf(true)
    private var prefsWritable by mutableStateOf(false)
    private var prefsMessage by mutableIntStateOf(R.string.prefs_loading)
    // Foreground resources use this lifecycle boundary, not the storage queue.
    override fun onResume() {
        super.onResume()
        active = foreground.enter() != null
    }
    override fun onPause() {
        foreground.leave()
        active = false
        super.onPause()
    }
    override fun onDestroy() {
        foreground.close()
        super.onDestroy()
    }
    private fun loadPreferences() {
        val directory = filesDir
        ProgressOwner.worker.execute {
            val result = ProgressOwner.prefs(directory).read()
            main.post {
                if (!isDestroyed) {
                    reduceMotion = result.value.reduceMotion
                    prefsWritable = result.status in setOf(ReadStatus.OK, ReadStatus.EMPTY)
                    prefsBusy = false
                    prefsMessage = if (prefsWritable) R.string.prefs_ready else R.string.prefs_blocked
                }
            }
        }
    }
    private fun changeMotion(value: Boolean) {
        if (prefsBusy || !prefsWritable || !active) return
        prefsBusy = true
        prefsMessage = R.string.saving
        val directory = filesDir
        ProgressOwner.worker.execute {
            val store = ProgressOwner.prefs(directory)
            val result = store.write(Preferences(value))
            val after = store.read()
            main.post {
                if (!isDestroyed) {
                    reduceMotion = after.value.reduceMotion
                    prefsWritable = result == WriteStatus.OK && after.status == ReadStatus.OK
                    prefsBusy = false
                    prefsMessage = if (prefsWritable) R.string.prefs_saved else R.string.prefs_blocked
                }
            }
        }
    }
    private fun load() {
        val directory = filesDir
        ProgressOwner.worker.execute {
            val result = ProgressOwner.get(directory).read()
            main.post {
                if (!isDestroyed) {
                    count = result.value.value
                    writable = result.status in setOf(ReadStatus.EMPTY, ReadStatus.OK)
                    busy = false
                    message = if (writable) R.string.ready else R.string.blocked
                }
            }
        }
    }
    private fun increment() {
        if (busy || !writable || !active) return
        busy = true
        message = R.string.saving
        val directory = filesDir
        ProgressOwner.worker.execute {
            val store = ProgressOwner.get(directory)
            val before = store.read()
            val result = if (before.status in setOf(ReadStatus.EMPTY, ReadStatus.OK))
                store.write(before.value.increment()) else WriteStatus.BLOCKED
            val after = store.read()
            main.post {
                if (!isDestroyed) {
                    count = after.value.value
                    writable = result == WriteStatus.OK && after.status == ReadStatus.OK
                    busy = false
                    message = if (writable) R.string.saved else R.string.blocked
                }
            }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        load()
        loadPreferences()
        setContent {
            MaterialTheme {
                Scaffold { padding ->
                    ResponsiveContent(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                        Text(stringResource(R.string.title), modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                        if (!busy || writable) Text(stringResource(R.string.count, count))
                        Button(onClick = ::increment, enabled = active && !busy && writable,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("progress-action")) {
                            Text(stringResource(R.string.increment))
                        }
                        Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        HorizontalDivider()
                        val motionLabel = stringResource(R.string.reduce_motion)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.reduce_motion), Modifier.weight(1f))
                            Switch(checked = reduceMotion, onCheckedChange = ::changeMotion,
                                enabled = active && !prefsBusy && prefsWritable,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = motionLabel })
                        }
                        Text(stringResource(prefsMessage), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Text(stringResource(if (active) R.string.foreground_active else R.string.foreground_paused))
                    }
                }
            }
        }
    }
}
