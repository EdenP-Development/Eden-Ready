package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class PlanEditorRuntimeTest {
    @get:Rule val compose=createComposeRule()
    @Test fun createEditAndReopenSerializedPlan() {
        val book=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        var stored=PlanCatalog()
        var fail=false
        compose.setContent {
            var catalog by remember {mutableStateOf(stored)}
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},
                    persistedPlans=catalog,onSavePlans={next,confirmed->
                        if(fail) confirmed(false)
                        else {
                            stored=PlanCatalogCodec.decode(PlanCatalogCodec.encode(next))
                            catalog=stored
                            confirmed(true)
                        }
                    })
            }
        }
        fun press(s:String)=compose.onNodeWithText(s).performScrollTo().performClick()
        fun enter(s:String,v:String)=compose.onNodeWithText(s).performScrollTo().performTextReplacement(v)
        compose.onNodeWithText("Plans").performClick()
        enter("New plan title","Synthetic plan")
        compose.runOnIdle {fail=true}
        press("Create plan")
        compose.runOnIdle {assertTrue(stored.plans.isEmpty());fail=false}
        press("Create plan")
        compose.onNodeWithText("Synthetic plan · Selected plan").assertExists()
        enter("Hazard or situation","Synthetic weather")
        enter("Plan notes","First line\nSecond line")
        press("Save plan details")
        compose.runOnIdle {
            assertEquals("Synthetic weather",stored.selected(w)!!.hazard)
            assertEquals("First line\nSecond line",stored.selected(w)!!.notes)
        }
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Plans").performClick()
        compose.onNodeWithText("Synthetic weather").assertExists()
        compose.onNodeWithText("First line\nSecond line").assertExists()
    }
    @Test fun unavailableMapDoesNotBlockPlansOrWorkspaces() {
        val book=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},mapAvailable=false)
            }
        }
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("Map record unavailable. Original preserved; editing disabled.").assertExists()
        compose.onNodeWithText("Plans").performClick()
        compose.onNodeWithText("New plan title").performScrollTo().performTextInput("Independent plan")
        compose.onNodeWithText("Create plan").performScrollTo().performClick()
        compose.onNodeWithText("Independent plan · Selected plan").assertExists()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Workspace name").assertIsEnabled()
    }

    @Test fun paceArrangementsSaveIndependentlyAndRetainFailedDraft() {
        val book=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        var stored=PlanCatalog().create(book,w,"Synthetic PACE")
        var fail=false
        compose.setContent {
            var catalog by remember {mutableStateOf(stored)}
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},
                    persistedPlans=catalog,onSavePlans={next,confirmed->
                        if(fail) confirmed(false)
                        else {
                            stored=PlanCatalogCodec.decode(PlanCatalogCodec.encode(next))
                            catalog=stored
                            confirmed(true)
                        }
                    })
            }
        }
        fun press(s:String)=compose.onNodeWithText(s).performScrollTo().performClick()
        fun enter(s:String,v:String)=compose.onNodeWithText(s).performScrollTo().performTextReplacement(v)
        compose.onNodeWithText("Plans").performClick()
        val tiers=listOf("Primary","Alternate","Contingency","Emergency")
        for(label in tiers) {
            enter("$label arrangement","Synthetic $label")
            press("Save ${label.lowercase()} arrangement")
        }
        compose.runOnIdle {
            assertEquals(4,stored.selected(w)!!.arrangements.size)
            fail=true
        }
        enter("Primary arrangement","Revised primary")
        press("Save primary arrangement")
        compose.runOnIdle {
            assertEquals("Synthetic Primary",stored.selected(w)!!.arrangements.first().instructions)
            fail=false
        }
        press("Save primary arrangement")
        compose.runOnIdle {
            val arrangements=stored.selected(w)!!.arrangements
            assertEquals(listOf("Revised primary","Synthetic Alternate","Synthetic Contingency","Synthetic Emergency"),
                arrangements.map {it.instructions})
        }
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Plans").performClick()
        compose.onNodeWithText("Revised primary").performScrollTo().assertExists()
        compose.onNodeWithText("Synthetic Emergency").performScrollTo().assertExists()
    }
}
