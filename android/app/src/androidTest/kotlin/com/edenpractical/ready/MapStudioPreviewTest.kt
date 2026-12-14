package com.edenpractical.ready

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertNotEquals
import java.util.UUID

class MapStudioPreviewTest {
    @get:Rule val compose = createComposeRule()
    private fun start() {
        val id = UUID.randomUUID().toString()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MapStudioPreview(id)
                }
            }
        }
    }
    private fun canvas() = compose.onNodeWithTag("map-preview-canvas")
    private fun state() = canvas().fetchSemanticsNode().config[SemanticsProperties.StateDescription]
    private fun click(label: String) {
        compose.onNodeWithText(label).performScrollTo().performClick()
        compose.waitForIdle()
    }
    @Test fun zoomAndReset() {
        start()
        val original = state()
        click("Zoom in")
        assertNotEquals(original, state())
        click("Zoom out")
        canvas().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, original))
        click("Zoom in")
        click("Reset view")
        canvas().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, original))
    }
    @Test fun directionalControlsAndReset() {
        start()
        val original = state()
        for (label in listOf("Left", "Right", "Up", "Down")) {
            click(label)
            assertNotEquals(original, state())
            click("Reset view")
            canvas().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, original))
        }
    }
    @Test fun canvasVerticalDragChangesViewportInsideScrollableParent() {
        start()
        canvas().performScrollTo()
        val original = state()
        canvas().performTouchInput {
            swipe(Offset(center.x, center.y), Offset(center.x, center.y + height * 0.25f), 400)
        }
        compose.waitForIdle()
        assertNotEquals(original, state())
    }
}
