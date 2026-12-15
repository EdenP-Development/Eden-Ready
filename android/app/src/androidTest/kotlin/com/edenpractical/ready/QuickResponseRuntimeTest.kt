package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class QuickResponseRuntimeTest {
    @get:Rule val compose=createComposeRule()

    @Test fun twoTapResponseDoesNotChangeSavedSelectionOrRecords() {
        val first=WorkspaceBook().add("Synthetic household",WorkspaceCategory.RESIDENCE)
        val other=first.selectedId!!
        val second=first.add("Synthetic facility",WorkspaceCategory.BUSINESS)
        val w=second.selectedId!!
        val locations=LocationDirectory().create(second,w,"Synthetic shelter",address="Synthetic shelter address")
        val maps=MapCatalog().create(second,w,"Synthetic evacuation map")
        val initial=PlanCatalog().create(second,w,"Synthetic response plan")
        val response=initial.selected(w)!!.edit("Synthetic response plan","Synthetic weather","Synthetic immediate instructions")
            .withAssembly(PlanAssembly(procedure="Synthetic accountability"))
            .arrange(ContingencyTier.ALTERNATE,"Synthetic fallback")
            .addContact("Synthetic coordinator")
            .withLinks(PlanLinks(primaryLocationId=locations.forWorkspace(w).single().id,mapId=maps.selected(w)!!.id),locations,maps)
        val plans=initial.replace(w,response).create(second,other,"Unrelated household plan").create(second,w,"Editing selection")
        val before=PlanCatalogCodec.encode(plans)
        val beforeMaps=MapCatalogCodec.encode(maps)
        val beforeLocations=LocationDirectoryCodec.encode(locations)
        var writes=0
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(second,false,false,"Workspaces ready",{_,_->writes++},{writes++},
                    persistedMaps=maps,onSaveMaps={_,_->writes++},
                    persistedPlans=plans,onSavePlans={_,_->writes++},
                    persistedLocations=locations,onSaveLocations={_,_->writes++})
            }
        }
        compose.onNodeWithText("Quick Response").assertIsDisplayed().performClick()
        compose.onNodeWithText("Unrelated household plan").assertDoesNotExist()
        compose.onNodeWithText("Synthetic response plan").assertIsDisplayed().performClick()
        compose.onNodeWithText("Synthetic immediate instructions").performScrollTo().assertExists()
        compose.onNodeWithText("Synthetic accountability").performScrollTo().assertExists()
        compose.onNodeWithText("Synthetic shelter address").performScrollTo().assertExists()
        compose.onNodeWithText("Open in Maps").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Synthetic coordinator").performScrollTo().assertExists()
        compose.onNodeWithText("Synthetic fallback").performScrollTo().assertExists()
        compose.onNodeWithText("Save plan details").assertDoesNotExist()
        compose.onNodeWithText("Edit contact").assertDoesNotExist()
        compose.onNodeWithText("Back to emergency plans").performScrollTo().performClick()
        compose.onNodeWithText("Return home").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(0,writes)
            assertEquals("Editing selection",plans.selected(w)!!.title)
            assertEquals(before,PlanCatalogCodec.encode(plans))
            assertEquals(beforeMaps,MapCatalogCodec.encode(maps))
            assertEquals(beforeLocations,LocationDirectoryCodec.encode(locations))
        }
    }

    @Test fun shortcutNavigationIsReadOnlyAndReversible() {
        val book=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val initial=PlanCatalog().create(book,w,"Synthetic plan")
        val plan=initial.selected(w)!!.edit("Synthetic plan","","Instructions ".repeat(500))
        val catalog=initial.replace(w,plan)
        var writes=0
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(book,false,false,"Workspaces ready",{_,_->writes++},{writes++},
                    persistedPlans=catalog,onSavePlans={_,_->writes++})
            }
        }
        compose.onNodeWithText("Quick Response").performClick()
        compose.onNodeWithText("Synthetic plan").performClick()
        val pairs=listOf("Instructions" to "Plan instructions","Accountability" to "Assembly and accountability",
            "Locations" to "Saved destinations","Map" to "Emergency map","Contacts" to "Emergency contacts",
            "Fallbacks" to "Fallback arrangements")
        for((shortcut,heading) in pairs) {
            compose.onNodeWithText(shortcut).performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText(heading).assertIsDisplayed()
        }
        compose.onAllNodesWithText("Back to shortcuts").onLast().performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Jump to").assertIsDisplayed()
        compose.runOnIdle {assertEquals(0,writes)}
    }

    @Test fun responseRetainsInstructionsWhenDependenciesUnavailable() {
        val book=WorkspaceBook().add("Synthetic household",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val locations=LocationDirectory().create(book,w,"Synthetic shelter")
        val maps=MapCatalog().create(book,w,"Synthetic map")
        val initial=PlanCatalog().create(book,w,"Synthetic emergency")
        val plan=initial.selected(w)!!.edit("Synthetic emergency","","Saved instructions")
            .withLinks(PlanLinks(primaryLocationId=locations.forWorkspace(w).single().id,mapId=maps.selected(w)!!.id),locations,maps)
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Workspaces ready",{_,_->},{},
                    persistedPlans=initial.replace(w,plan),locationAvailable=false,mapAvailable=false)
            }
        }
        compose.onNodeWithText("Quick Response").performClick()
        compose.onNodeWithText("Synthetic emergency").performClick()
        compose.onNodeWithText("Saved instructions").performScrollTo().assertExists()
        compose.onNodeWithText("Linked location unavailable. Review your saved plan.").performScrollTo().assertExists()
        compose.onNodeWithText("Linked map unavailable.").performScrollTo().assertExists()
        compose.onNodeWithText("Open in Maps").assertDoesNotExist()
    }
}
