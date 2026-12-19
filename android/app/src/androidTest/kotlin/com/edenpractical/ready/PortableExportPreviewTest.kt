package com.edenpractical.ready

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PortableExportPreviewTest {
    @get:Rule val compose=createComposeRule()
    private val book=WorkspaceBook().add("Synthetic household",WorkspaceCategory.RESIDENCE)
    private val w=book.selectedId!!
    private val maps=MapCatalog().create(book,w,"Linked drawing").create(book,w,"Unrelated drawing")
    private val locations=LocationDirectory().create(book,w,"Linked shelter").create(book,w,"Unrelated shelter")
    private val initial=PlanCatalog().create(book,w,"Weather response")
    private val plan=initial.selected(w)!!.addContact("Synthetic contact").withLinks(
        PlanLinks(locations.locations.first().id,null,maps.documents.first().id),locations,maps)
    private val plans=initial.replace(w,plan).create(book,w,"Fire response")
    private val directory=mutableStateOf(locations)
    private val available=mutableStateOf(true)
    private fun show() {
        compose.setContent {MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PortableExportPreview(book,w,plans,maps,directory.value,available.value)
            }
        }}
    }
    private fun click(text:String)=compose.onNodeWithText(text).performScrollTo().performClick()
    @Test fun selectedPlanPreviewIncludesDependenciesAndInvalidatesOnEdit() {
        val before=PlanCatalogCodec.encode(plans)
        show()
        compose.onNodeWithText("Preview package").performScrollTo().assertIsNotEnabled()
        click("Weather response")
        click("Preview package")
        compose.onNodeWithText("Plans: 1").performScrollTo().assertExists()
        compose.onNodeWithText("Contacts: 1").performScrollTo().assertExists()
        compose.onNodeWithText("Linked drawing").performScrollTo().assertExists()
        compose.onNodeWithText("Linked shelter").performScrollTo().assertExists()
        compose.onNodeWithText("Unrelated drawing").assertDoesNotExist()
        compose.onNodeWithText("Unrelated shelter").assertDoesNotExist()
        compose.onNodeWithText("Shared copies cannot be remotely recalled.",substring=true).performScrollTo().assertExists()
        compose.onNodeWithText("Revision (optional)").performScrollTo().performTextInput("Rev 2")
        compose.onNodeWithText("Included information").assertDoesNotExist()
        click("Preview package")
        compose.onNodeWithText("Revision: Rev 2").performScrollTo().assertExists()
        compose.runOnIdle {assertEquals(before,PlanCatalogCodec.encode(plans))}
    }
    @Test fun wholeWorkspaceAndUnavailableResources() {
        show()
        click("Entire workspace")
        click("Preview package")
        compose.onNodeWithText("Plans: 2").performScrollTo().assertExists()
        compose.onNodeWithText("Unrelated drawing").performScrollTo().assertExists()
        compose.onNodeWithText("Unrelated shelter").performScrollTo().assertExists()
        compose.runOnIdle {directory.value=LocationDirectory()}
        compose.onNodeWithText("Included information").assertDoesNotExist()
        click("Preview package")
        compose.onNodeWithText("Unable to prepare package.",substring=true).performScrollTo().assertExists()
        compose.runOnIdle {available.value=false}
        compose.onNodeWithText("Saved records unavailable. Export preview disabled.").assertExists()
        compose.onNodeWithText("Preview package").assertDoesNotExist()
    }
    @Test fun explicitConfirmationCanBeCancelledWithoutSaving() {
        show()
        click("Weather response")
        click("Preview package")
        click("Save test package")
        compose.onNodeWithText("Save unencrypted test package?").assertExists()
        compose.onNodeWithText("Anyone with access to this file",substring=true).assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Save unencrypted test package?").assertDoesNotExist()
        compose.onNodeWithText("Save test package").assertIsEnabled()
        compose.onNodeWithText("Package saved and verified.").assertDoesNotExist()
    }
}
