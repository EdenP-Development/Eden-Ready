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
import java.util.UUID

class WallDrawingTest {
    @get:Rule val compose = createComposeRule()
    @Test fun placeAndCancelWall() {
        val initial = MapDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Wall test")
        compose.setContent {
            var doc by remember { mutableStateOf(initial) }
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MapStudioCanvas(doc, onChange = { doc = it })
                }
            }
        }
        fun click(label: String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(fraction: Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width * fraction, height * 0.4f))
            }
        }
        click("Draw wall")
        point(0.2f)
        compose.onNodeWithText("Tap the second wall endpoint.").assertExists()
        click("Cancel wall")
        compose.onNodeWithContentDescription("Map Wall test, 0 elements.").assertExists()
        point(0.2f)
        point(0.7f)
        compose.onNodeWithContentDescription("Map Wall test, 1 elements.").assertExists()
        click("Navigate")
        point(0.4f)
        compose.onNodeWithContentDescription("Map Wall test, 1 elements.").assertExists()
    }
}
