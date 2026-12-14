package com.edenpractical.ready

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Small-screen content can scroll only by its actual overflow.
 * No fixed content height or forced extra scroll range. Caller supplies safe insets.
 * Width cap is an optional form/menu default, not a gameplay viewport.
 */
@Composable
fun ResponsiveContent(
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val inset = if (maxWidth < 360.dp) 16.dp else 24.dp
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth()
                .verticalScroll(scroll).padding(inset).testTag("starter-content"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}
