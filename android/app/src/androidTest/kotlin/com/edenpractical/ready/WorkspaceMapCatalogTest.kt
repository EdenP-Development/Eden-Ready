package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test

class WorkspaceMapCatalogTest {
    @get:Rule val compose = createComposeRule()
    private fun click(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
    private fun tab(text: String) {
        compose.onNodeWithText(text).performClick()
    }
    private fun enter(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextInput(value)
    }
    @Test fun createRenameAndSwitchWorkspaces() {
        val initial = WorkspaceBook().add("Test Home", WorkspaceCategory.RESIDENCE)
            .add("Test Shop", WorkspaceCategory.BUSINESS)
        compose.setContent {
            var book by remember { mutableStateOf(initial) }
            MaterialTheme {
                WorkspaceScreen(book, false, true, "Synthetic test", { _, _ -> },
                    { id -> book = WorkspaceBook(book.entries, id) })
            }
        }
        tab("Maps")
        enter("New map name", "Shop drawing")
        click("Create map")
        compose.onNodeWithText("Drawing: Shop drawing").assertExists()
        enter("Rename selected map", "Shop revised")
        click("Rename map")
        compose.onNodeWithText("Drawing: Shop revised").assertExists()
        tab("Home")
        click("Test Home · Residence")
        tab("Maps")
        compose.onNodeWithText("No maps in this workspace.").assertExists()
        compose.onNodeWithText("Drawing: Shop revised").assertDoesNotExist()
        enter("New map name", "Home drawing")
        click("Create map")
        compose.onNodeWithText("Drawing: Home drawing").assertExists()
        tab("Home")
        click("Test Shop · Business")
        tab("Maps")
        compose.onNodeWithText("Drawing: Shop revised").assertExists()
        compose.onNodeWithText("Drawing: Home drawing").assertDoesNotExist()
    }
}
