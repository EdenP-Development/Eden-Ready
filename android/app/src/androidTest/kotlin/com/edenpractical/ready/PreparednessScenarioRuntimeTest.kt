package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PreparednessScenarioRuntimeTest {
    @get:Rule val compose=createComposeRule()

    @Test fun householdSevereWeather() = scenario(false)
    @Test fun businessEvacuation() = scenario(true)

    private fun scenario(business:Boolean) {
        val category=if(business) WorkspaceCategory.BUSINESS else WorkspaceCategory.RESIDENCE
        val name=if(business) "Synthetic facility" else "Synthetic household"
        val book=WorkspaceBook().add(name,category)
        val w=book.selectedId!!
        val title=if(business) "Synthetic evacuation" else "Synthetic severe weather"
        val primary=if(business) "Assembly A" else "Shelter A"
        val alternate=if(business) "Assembly B" else "Shelter B"
        val kind=if(business) LocationCategory.ASSEMBLY else LocationCategory.SHELTER
        val directory=LocationDirectory().create(book,w,primary,kind,"Synthetic address A",GeoCoordinates(12.5,-45.25),"Synthetic access A")
            .create(book,w,alternate,kind,"Synthetic address B",notes="Synthetic access B")
        val maps=MapCatalog().create(book,w,"Synthetic response drawing")
        val drawing=maps.selected(w)!!.add(MapElement(UUID.randomUUID().toString(),MapKind.EXIT,listOf(MapPoint(20.0,20.0)),"Synthetic exit"))
            .add(MapElement(UUID.randomUUID().toString(),MapKind.PRIMARY_ROUTE,listOf(MapPoint(0.0,0.0),MapPoint(20.0,20.0)),"Synthetic route"))
        val storedMaps=MapCatalogCodec.decode(MapCatalogCodec.encode(maps.replace(w,drawing)))
        val storedLocations=LocationDirectoryCodec.decode(LocationDirectoryCodec.encode(directory))
        val catalog=PlanCatalog().create(book,w,title)
        var plan=catalog.selected(w)!!.edit(title,"Synthetic hazard","Synthetic immediate response")
            .withAssembly(PlanAssembly(primary,alternate,"Synthetic lead","Synthetic headcount procedure"))
            .addContact("Synthetic lead contact")
        plan=plan.replaceContact(plan.contacts.single().copy(phone="+12025550101",email="lead@example.invalid",responsibility="Synthetic responsibility"))
            .addContact("Synthetic backup contact")
        ContingencyTier.entries.forEach {plan=plan.arrange(it,"Synthetic fallback "+it.name)}
        plan=plan.withLinks(PlanLinks(directory.forWorkspace(w)[0].id,directory.forWorkspace(w)[1].id,drawing.id),directory,storedMaps)
        val saved=PlanCatalogCodec.decode(PlanCatalogCodec.encode(catalog.replace(w,plan)))
        val before=PlanCatalogCodec.encode(saved)
        var writes=0
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(book,false,false,"Workspaces ready",{_,_->writes++},{writes++},
                    persistedMaps=storedMaps,onSaveMaps={_,_->writes++},
                    persistedPlans=saved,onSavePlans={_,_->writes++},
                    persistedLocations=storedLocations,onSaveLocations={_,_->writes++})
            }
        }
        compose.onNodeWithText("Quick Response").assertIsDisplayed().performClick()
        compose.onNodeWithText(title).assertIsDisplayed().performClick()
        listOf("Synthetic immediate response","Synthetic headcount procedure","Synthetic address A","12.5, -45.25",
            "Synthetic access A","Synthetic address B","Synthetic access B","Synthetic lead contact",
            "Synthetic responsibility","Synthetic backup contact").forEach {
            compose.onNodeWithText(it).performScrollTo().assertExists()
        }
        compose.onNodeWithContentDescription("Map Synthetic response drawing, 2 elements.").performScrollTo().assertExists()
        listOf("Call","Text","Email").forEach {compose.onNodeWithText(it).performScrollTo().assertIsEnabled()}
        ContingencyTier.entries.forEach {compose.onNodeWithText("Synthetic fallback "+it.name).performScrollTo().assertExists()}
        compose.onNodeWithText("Save plan details").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(0,writes)
            assertEquals(before,PlanCatalogCodec.encode(saved))
            assertEquals(drawing.elements,storedMaps.selected(w)!!.elements)
            assertEquals(directory.locations,storedLocations.locations)
        }
    }
}
