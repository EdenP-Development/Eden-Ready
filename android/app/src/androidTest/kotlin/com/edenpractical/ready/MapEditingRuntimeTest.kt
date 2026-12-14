package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test

class MapEditingRuntimeTest {
    @get:Rule val compose=createComposeRule()
    @Test fun editAndRestoreIndependentMaps() {
        val initial=WorkspaceBook().add("Test Home",WorkspaceCategory.RESIDENCE)
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(initial,false,true,"Synthetic test",{_,_->},{})
            }
        }
        fun press(label:String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun create(name:String) {
            compose.onNodeWithText("New map name").performScrollTo().performTextInput(name)
            press("Create map")
        }
        fun count(name:String,n:Int) {
            compose.onNodeWithContentDescription("Map $name, $n elements.").assertExists()
        }
        fun point(x:Float,y:Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width*x,height*y))
            }
        }
        compose.onNodeWithText("Maps").performClick()
        create("First")
        press("Draw wall")
        point(0.2f,0.4f)
        point(0.7f,0.4f)
        count("First",1)
        press("Select element")
        point(0.45f,0.4f)
        compose.onNodeWithText("Selected: wall").assertExists()
        press("Next point")
        press("Point down")
        compose.onNodeWithText("Element label").performScrollTo().performTextInput("North wall")
        press("Apply label")
        press("Move right")
        press("Delete element")
        count("First",0)
        press("Undo")
        count("First",1)
        create("Second")
        compose.onNodeWithText("Undo").assertIsNotEnabled()
        count("Second",0)
        press("First")
        compose.onNodeWithText("Redo").assertIsEnabled()
        press("Redo")
        count("First",0)
        press("Undo")
        count("First",1)
    }
}
