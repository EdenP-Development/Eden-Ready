package com.edenpractical.ready
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isDisplayed
import androidx.test.platform.app.InstrumentationRegistry
import android.util.AtomicFile
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class StarterTest {
    private val file get() = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,"progress.record")
    private val prefsFile get() = File(file.parentFile,"preferences.record")
    private val clean = object : ExternalResource() {
        override fun before() { AtomicFile(file).delete(); AtomicFile(prefsFile).delete() }
        override fun after() { AtomicFile(file).delete(); AtomicFile(prefsFile).delete() }
    }
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules = RuleChain.outerRule(clean).around(compose)
    private fun waitText(text: String) {
        compose.waitUntil(10000) { compose.onNodeWithText(text).isDisplayed() }
    }
    @Test fun counterInteractionAndRecreation() {
        waitText("Progress ready.")
        compose.onNodeWithText("Count: 0").assertIsDisplayed()
        compose.onNodeWithText("Add one").assertIsEnabled().performClick()
        waitText("Saved locally.")
        compose.onNodeWithText("Count: 1").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        waitText("Progress ready.")
        compose.onNodeWithText("Count: 1").assertIsDisplayed()
    }
    @Test fun malformedRecordBlocksUiWrites() {
        waitText("Progress ready.")
        val bytes = "broken".toByteArray()
        file.writeBytes(bytes)
        compose.activityRule.scenario.recreate()
        waitText("Progress unavailable or not saved. Restart to retry; existing record was not reset.")
        compose.onNodeWithText("Add one").assertIsNotEnabled()
        assertArrayEquals(bytes,file.readBytes())
    }
    @Test fun preferencesPersistIndependentlyAcrossRecreation() {
        waitText("Progress ready.")
        waitText("Preferences ready.")
        val toggle = compose.onNodeWithContentDescription("Reduce motion")
        toggle.assertIsOff().performClick()
        waitText("Preferences saved.")
        toggle.assertIsOn()
        compose.onNodeWithText("Count: 0").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        waitText("Preferences ready.")
        toggle.assertIsOn()
        compose.onNodeWithText("Count: 0").assertIsDisplayed()
    }
    @Test fun pauseAndResumeGate() {
        waitText("Progress ready.")
        waitText("Foreground active.")
        val scenario = compose.activityRule.scenario
        // Observe the actual activity lifecycle callbacks on the main thread.
        // Avoid ActivityScenario's synthetic STARTED transition (a transient
        // activity-monitor state on some emulator runs). Home is a real interruption.
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var activity: MainActivity
        var first = 0L
        scenario.onActivity {
            activity = it
            first = requireNotNull(it.foregroundLease())
        }
        val paused = java.util.concurrent.CountDownLatch(1)
        val resumed = java.util.concurrent.CountDownLatch(1)
        val callbackFailure = java.util.concurrent.atomic.AtomicReference<Throwable?>()
        var armed = false // main-thread only
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            // Lifecycle ON_PAUSE is dispatched before Activity.onPause; post to
            // the main queue to observe the gate after the callback completes.
            if (armed && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_RESUME)) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    try {
                        if (event == Lifecycle.Event.ON_PAUSE) {
                            assertNull(activity.foregroundLease())
                            assertFalse(activity.acceptsForegroundLease(first))
                        } else {
                            val second = requireNotNull(activity.foregroundLease())
                            assertNotEquals(first, second)
                            assertFalse(activity.acceptsForegroundLease(first))
                            assertTrue(activity.acceptsForegroundLease(second))
                        }
                    } catch (failure: Throwable) {
                        callbackFailure.compareAndSet(null, failure)
                    } finally {
                        if (event == Lifecycle.Event.ON_PAUSE) paused.countDown() else resumed.countDown()
                    }
                }
            }
        }
        // Add observer while resumed; ignore its initial synchronous catch-up.
        instrumentation.runOnMainSync {
            activity.lifecycle.addObserver(observer)
            armed = true
        }
        instrumentation.waitForIdleSync()
        try {
            assertTrue(instrumentation.uiAutomation.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME))
            assertTrue("Activity did not pause", paused.await(15, java.util.concurrent.TimeUnit.SECONDS))
            val intent = android.content.Intent(activity, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            instrumentation.targetContext.startActivity(intent)
            assertTrue("Activity did not resume", resumed.await(15, java.util.concurrent.TimeUnit.SECONDS))
            callbackFailure.get()?.let { throw AssertionError("Lifecycle gate assertion failed", it) }
        } finally {
            instrumentation.runOnMainSync { activity.lifecycle.removeObserver(observer) }
        }
        waitText("Foreground active.")
        compose.onNodeWithText("Add one").assertIsEnabled()
        compose.onNodeWithText("Count: 0").assertIsDisplayed()
    }
    @Test fun invalidPreferencesDoNotBlockProgress() {
        waitText("Preferences ready.")
        val raw = "bad preference record".toByteArray()
        prefsFile.writeBytes(raw)
        compose.activityRule.scenario.recreate()
        waitText("Preferences unavailable or not saved.")
        compose.onNodeWithContentDescription("Reduce motion").assertIsNotEnabled()
        waitText("Progress ready.")
        compose.onNodeWithText("Add one").assertIsEnabled().performClick()
        waitText("Saved locally.")
        assertArrayEquals(raw,prefsFile.readBytes())
    }
    @Test fun nativeControlsHaveMinimumTargets() {
        waitText("Progress ready.")
        waitText("Preferences ready.")
        compose.onNodeWithTag("progress-action").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Reduce motion").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }
}
