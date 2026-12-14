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
}
