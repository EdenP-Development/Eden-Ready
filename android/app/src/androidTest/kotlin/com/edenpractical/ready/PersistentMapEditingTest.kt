package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class PersistentMapEditingTest {
    @get:Rule val compose=createComposeRule()
    @Test fun confirmedGeometryAndFailedSaveDoNotCorruptHistory() {
        val book=WorkspaceBook().add("Test Home",WorkspaceCategory.RESIDENCE)
        val wid=book.selectedId!!
        var stored=MapCatalog().create(book,wid,"Persistent")
        var fail=false
        compose.setContent {
            var catalog by remember { mutableStateOf(stored) }
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{},
                    persistedMaps=catalog,onSaveMaps={next,confirmed->
                        if(fail) confirmed(false)
                        else {
                            stored=MapCatalogCodec.decode(MapCatalogCodec.encode(next))
                            catalog=stored
                            confirmed(true)
                        }
                    })
            }
        }
        fun press(label:String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(x:Float,y:Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width*x,height*y))
            }
        }
        fun count(n:Int) { compose.onNodeWithContentDescription("Map Persistent, $n elements.").assertExists() }
        compose.onNodeWithText("Maps").performClick()
        press("Place exit")
        point(0.4f,0.4f)
        count(1)
        compose.runOnIdle { fail=true }
        point(0.7f,0.6f)
        count(1)
        compose.runOnIdle {
            assertEquals(1,stored.selected(wid)!!.elements.size)
            fail=false
        }
        press("Undo")
        count(0)
        compose.runOnIdle { assertTrue(stored.selected(wid)!!.elements.isEmpty());fail=true }
        press("Redo")
        count(0)
        compose.onNodeWithText("Redo").assertIsEnabled()
        compose.runOnIdle { fail=false }
        press("Redo")
        count(1)
        compose.runOnIdle { assertEquals(MapKind.EXIT,stored.selected(wid)!!.elements.single().kind) }
    }

    @Test fun allToolsPersistAndWorkspacesStayIndependent() {
        val first=WorkspaceBook().add("Home",WorkspaceCategory.RESIDENCE)
        val a=first.selectedId!!
        val initial=first.add("Office",WorkspaceCategory.BUSINESS).select(a)
        val b=initial.entries.first { it.id!=a }.id
        var stored=MapCatalog().create(initial,a,"Home map").create(initial,b,"Office map")
        compose.setContent {
            var book by remember { mutableStateOf(initial) }
            var catalog by remember { mutableStateOf(stored) }
            MaterialTheme {
                WorkspaceScreen(book,false,true,"Synthetic test",{_,_->},{book=book.select(it)},
                    persistedMaps=catalog,onSaveMaps={next,confirmed->
                        stored=MapCatalogCodec.decode(MapCatalogCodec.encode(next))
                        catalog=stored
                        confirmed(true)
                    })
            }
        }
        fun press(label:String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(x:Float,y:Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width*x,height*y))
            }
        }
        compose.onNodeWithText("Maps").performClick()
        press("Draw wall");point(.2f,.2f);point(.8f,.2f)
        press("Draw door");point(.2f,.3f);point(.4f,.3f)
        press("Place exit");point(.8f,.3f)
        press("Assembly point");point(.8f,.7f)
        press("Equipment");press("Extinguisher");point(.2f,.6f)
        press("Primary route");point(.2f,.4f);point(.8f,.4f);press("Finish route")
        press("Alternate route");point(.2f,.5f);point(.8f,.5f);press("Finish route")
        compose.onNodeWithContentDescription("Map Home map, 7 elements.").assertExists()
        compose.runOnIdle {
            assertEquals(MapKind.entries.toSet(),stored.selected(a)!!.elements.map { it.kind }.toSet())
            assertEquals("Fire extinguisher",stored.selected(a)!!.elements.single { it.kind==MapKind.EQUIPMENT }.label)
            assertTrue(stored.selected(b)!!.elements.isEmpty())
        }
        compose.onAllNodesWithText("Home").filter(hasClickAction()).onFirst().performClick()
        press("Office · Business")
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithContentDescription("Map Office map, 0 elements.").assertExists()
        press("Place exit");point(.5f,.5f)
        compose.runOnIdle {
            assertEquals(7,stored.selected(a)!!.elements.size)
            assertEquals(1,stored.selected(b)!!.elements.size)
        }
    }
}
