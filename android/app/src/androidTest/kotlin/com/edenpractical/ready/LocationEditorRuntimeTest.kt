package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class LocationEditorRuntimeTest {
    @get:Rule val compose=createComposeRule()

    @Test fun createEditAndReopenLocation() {
        val book=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        var stored=LocationDirectory()
        var fail=false
        compose.setContent {
            var directory by remember {mutableStateOf(stored)}
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},
                    persistedLocations=directory,onSaveLocations={next,confirmed->
                        if(fail) confirmed(false)
                        else {
                            stored=LocationDirectoryCodec.decode(LocationDirectoryCodec.encode(next))
                            directory=stored
                            confirmed(true)
                        }
                    })
            }
        }
        fun press(s:String)=compose.onNodeWithText(s).performScrollTo().performClick()
        fun enter(s:String,v:String)=compose.onNodeWithText(s).performScrollTo().performTextReplacement(v)
        compose.onNodeWithText("Maps").performClick()
        press("Saved locations")
        enter("Location name","Synthetic shelter")
        enter("Street address","Synthetic address")
        enter("Latitude","12.5")
        compose.onNodeWithText("Create location").performScrollTo().assertIsNotEnabled()
        enter("Longitude","181")
        compose.onNodeWithText("Create location").performScrollTo().assertIsNotEnabled()
        enter("Longitude","-45.25")
        enter("Location notes","Synthetic notes")
        compose.runOnIdle {fail=true}
        press("Create location")
        compose.runOnIdle {assertTrue(stored.locations.isEmpty());fail=false}
        press("Create location")
        compose.runOnIdle {
            val location=stored.forWorkspace(w).single()
            assertEquals("Synthetic shelter",location.name)
            assertEquals("Synthetic address",location.address)
            assertEquals(GeoCoordinates(12.5,-45.25),location.coordinates)
            assertEquals("Synthetic notes",location.notes)
        }
        press("Edit location")
        enter("Street address","Revised synthetic address")
        press("Save location")
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("Revised synthetic address").performScrollTo().assertExists()
        compose.onNodeWithText("Open in Maps").performScrollTo().assertIsEnabled()
        compose.runOnIdle {assertEquals(GeoCoordinates(12.5,-45.25),stored.forWorkspace(w).single().coordinates)}
    }

    @Test fun unavailableDirectoryDoesNotBlockMapStudio() {
        val book=WorkspaceBook().add("Synthetic facility",WorkspaceCategory.BUSINESS)
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},locationAvailable=false)
            }
        }
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("Saved locations").performClick()
        compose.onNodeWithText("Location record unavailable. Original preserved; editing disabled.").assertExists()
        compose.onNodeWithText("Map Studio").performClick()
        compose.onNodeWithText("New map name").performScrollTo().assertIsEnabled()
    }
}
