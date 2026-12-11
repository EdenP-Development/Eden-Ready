package com.edenpractical.ready

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ResponsiveContentTest {
    @get:Rule val compose = createComposeRule()
    @Test fun fittingContentHasZeroScrollRange() {
        val scroll = ScrollState(0)
        compose.setContent {
            Box(Modifier.size(280.dp, 240.dp)) {
                ResponsiveContent(Modifier.fillMaxSize(), scroll) {
                    Text("Short menu")
                }
            }
        }
        compose.runOnIdle { assertEquals(0, scroll.maxValue) }
    }
    @Test fun constrainedLargeTextHasRealOverflow() {
        val scroll = ScrollState(0)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                Box(Modifier.size(280.dp, 140.dp)) {
                    ResponsiveContent(Modifier.fillMaxSize(), scroll) {
                        repeat(8) { Text("Accessible menu item "+it, fontSize = 20.sp) }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(scroll.maxValue > 0 && scroll.maxValue < Int.MAX_VALUE)
        }
    }
}
