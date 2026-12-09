package com.edenpractical.ready

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import android.util.AtomicFile
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class StarterTest {
    private val file get()=File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,"workspaces.record")
    private val clean=object: ExternalResource(){
        override fun before(){AtomicFile(file).delete()}
        override fun after(){AtomicFile(file).delete()}
    }
    private val compose=createAndroidComposeRule<MainActivity>()
    @get:Rule val rules=RuleChain.outerRule(clean).around(compose)
    private fun waitText(text:String){
        compose.waitUntil(10000){compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
    }
    private fun create(name:String){
        compose.onNodeWithText("Workspace name").performTextReplacement(name)
        compose.onNodeWithText("Create workspace").performScrollTo().performClick()
        waitText("Workspace saved")
    }
    @Test fun workspaceSurvivesActivityRecreation(){
        waitText("Workspaces ready")
        create("Synthetic Home")
        val before=file.readBytes()
        compose.activityRule.scenario.recreate()
        waitText("Workspaces ready")
        compose.onNodeWithText("Synthetic Home · Residence · Selected").assertExists()
        assertArrayEquals(before,file.readBytes())
    }
    @Test fun malformedRecordBlocksEditing(){
        waitText("Workspaces ready")
        val raw="broken".toByteArray()
        file.writeBytes(raw)
        compose.activityRule.scenario.recreate()
        waitText("Workspace record unavailable. Original preserved; editing disabled.")
        compose.onNodeWithText("Create workspace").performScrollTo().assertIsNotEnabled()
        assertArrayEquals(raw,file.readBytes())
    }
    @Test fun navigationDoesNotClaimUnimplementedFeatures(){
        waitText("Workspaces ready")
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("This module is planned and is not yet available.").assertExists()
        compose.onNodeWithText("Return home").performClick()
        compose.onNodeWithText("Your workspaces").assertExists()
    }
}
