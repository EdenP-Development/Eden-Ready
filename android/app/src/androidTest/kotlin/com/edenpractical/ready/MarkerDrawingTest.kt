package com.edenpractical.ready

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import java.util.UUID

class MarkerDrawingTest {
    @get:Rule val compose = createComposeRule()
    @Test fun labeledEquipmentAndAssemblyPlacement() {
        var latest = MapDocument(UUID.randomUUID().toString(),UUID.randomUUID().toString(),"Marker test")
        compose.setContent {
            var doc by remember { mutableStateOf(latest) }
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MapStudioCanvas(doc,onChange={doc=it;latest=it})
                }
            }
        }
        fun press(label:String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(fraction:Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width*fraction,height*0.4f))
            }
        }
        press("Equipment")
        press("AED")
        point(0.3f)
        compose.onNodeWithContentDescription("Map Marker test, 1 elements.").assertExists()
        press("Assembly point")
        compose.onNodeWithText("Marker label (optional)").performScrollTo().performTextInput("North lot")
        point(0.7f)
        compose.onNodeWithContentDescription("Map Marker test, 2 elements.").assertExists()
        compose.runOnIdle {
            assertEquals(listOf(MapKind.EQUIPMENT,MapKind.RALLY),latest.elements.map{it.kind})
            assertEquals(listOf("AED","North lot"),latest.elements.map{it.label})
        }
    }
}
