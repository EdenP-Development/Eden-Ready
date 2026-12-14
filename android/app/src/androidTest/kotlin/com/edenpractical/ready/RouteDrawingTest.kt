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

class RouteDrawingTest {
    @get:Rule val compose = createComposeRule()
    @Test fun finishAndCancelRoutes() {
        var latest=MapDocument(UUID.randomUUID().toString(),UUID.randomUUID().toString(),"Route test")
        compose.setContent {
            var doc by remember { mutableStateOf(latest) }
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MapStudioCanvas(doc,onChange={doc=it;latest=it})
                }
            }
        }
        fun press(label:String) { compose.onNodeWithText(label).performScrollTo().performClick() }
        fun point(x:Float,y:Float) {
            compose.onNodeWithTag("map-preview-canvas").performScrollTo().performTouchInput {
                click(Offset(width*x,height*y))
            }
        }
        press("Primary route")
        compose.onNodeWithText("Finish route").assertIsNotEnabled()
        point(0.2f,0.3f)
        point(0.5f,0.3f)
        point(0.5f,0.6f)
        compose.onNodeWithText("Tap route waypoints in travel order. 3 points.").assertExists()
        press("Remove point")
        point(0.7f,0.6f)
        press("Finish route")
        compose.onNodeWithContentDescription("Map Route test, 1 elements.").assertExists()
        point(0.2f,0.4f)
        press("Alternate route")
        compose.onNodeWithText("Tap route waypoints in travel order. 0 points.").assertExists()
        point(0.3f,0.3f)
        press("Cancel alternate route")
        compose.onNodeWithContentDescription("Map Route test, 1 elements.").assertExists()
        point(0.3f,0.3f)
        point(0.8f,0.6f)
        press("Finish route")
        compose.onNodeWithContentDescription("Map Route test, 2 elements.").assertExists()
        compose.runOnIdle {
            assertEquals(listOf(MapKind.PRIMARY_ROUTE,MapKind.ALTERNATE_ROUTE),latest.elements.map{it.kind})
            assertEquals(listOf(3,2),latest.elements.map{it.points.size})
        }
    }
}
