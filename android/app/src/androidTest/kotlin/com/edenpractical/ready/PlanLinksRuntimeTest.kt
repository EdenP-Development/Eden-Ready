package com.edenpractical.ready

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PlanLinksRuntimeTest {
    @get:Rule val compose=createComposeRule()
    @Test fun chooseAndSaveWorkspaceResources() {
        val first=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        val w=first.selectedId!!
        val book=first.add("Synthetic facility",WorkspaceCategory.BUSINESS)
        val other=book.selectedId!!
        val locations=LocationDirectory().create(book,w,"Synthetic shelter").create(book,other,"Unrelated shelter")
        val maps=MapCatalog().create(book,w,"Synthetic map").create(book,other,"Unrelated map")
        val initial=PlanCatalog().create(book,w,"Synthetic plan")
        var saved=initial
        var reject=true
        compose.setContent {
            var catalog by remember {mutableStateOf(initial)}
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PlanLinksEditor(catalog.selected(w)!!,locations,maps,true,true,true) {
                        if(!reject) {
                            saved=PlanCatalogCodec.decode(PlanCatalogCodec.encode(catalog.replace(w,it)))
                            catalog=saved
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Primary saved location").performScrollTo().performClick()
        compose.onNodeWithText("Unrelated shelter").assertDoesNotExist()
        compose.onNodeWithText("Synthetic shelter").performClick()
        compose.onNodeWithContentDescription("Associated map").performScrollTo().performClick()
        compose.onNodeWithText("Unrelated map").assertDoesNotExist()
        compose.onNodeWithText("Synthetic map").performClick()
        compose.onNodeWithText("Save linked resources").performScrollTo().performClick()
        compose.runOnIdle {assertEquals(PlanLinks(),saved.selected(w)!!.links);reject=false}
        compose.onNodeWithText("Save linked resources").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(locations.forWorkspace(w).single().id,saved.selected(w)!!.links.primaryLocationId)
            assertEquals(maps.selected(w)!!.id,saved.selected(w)!!.links.mapId)
        }
        compose.onNodeWithText("Save linked resources").assertIsNotEnabled()
    }
}
