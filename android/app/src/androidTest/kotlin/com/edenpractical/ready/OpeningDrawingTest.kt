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

class OpeningDrawingTest {
    @get:Rule val compose = createComposeRule()
    @Test fun placeDoorAndExitWithoutRetainingDraft() {
        var latest = MapDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Opening test")
        compose.setContent {
            var doc by remember { mutableStateOf(latest) }
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MapStudioCanvas(doc, onChange = { doc = it; latest = it })
                }
            }
        }
        fun press(label: String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(fraction: Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width * fraction, height * 0.4f))
            }
        }
        press("Draw wall")
        point(0.2f)
        press("Draw door")
        point(0.3f)
        compose.onNodeWithText("Tap the second door endpoint.").assertExists()
        press("Cancel door")
        compose.onNodeWithContentDescription("Map Opening test, 0 elements.").assertExists()
        point(0.3f)
        point(0.6f)
        compose.onNodeWithContentDescription("Map Opening test, 1 elements.").assertExists()
        press("Place exit")
        point(0.7f)
        compose.onNodeWithContentDescription("Map Opening test, 2 elements.").assertExists()
        compose.runOnIdle { assertEquals(listOf(MapKind.DOOR, MapKind.EXIT), latest.elements.map { it.kind }) }
    }
}
