package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AdaptiveWindowWidth {
    COMPACT,   // < 600dp (phones, narrow split-screen)
    MEDIUM,    // 600..839dp (foldables, small tablets, landscape phones)
    EXPANDED   // >= 840dp (tablets, desktop/large landscape)
}

fun classifyWindowWidth(width: Dp): AdaptiveWindowWidth = when {
    width < 600.dp -> AdaptiveWindowWidth.COMPACT
    width < 840.dp -> AdaptiveWindowWidth.MEDIUM
    else -> AdaptiveWindowWidth.EXPANDED
}

fun adaptiveHorizontalPadding(width: Dp): Dp = when {
    width < 340.dp -> 12.dp
    width < 600.dp -> 16.dp
    else -> 24.dp
}

/**
 * Centers content within a readable maximum width on tablets, foldables, and landscape
 * viewports while letting phones use full fluid width with comfortable edge padding.
 */
@Composable
fun AdaptiveContentContainer(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 660.dp,
    content: @Composable (windowWidth: AdaptiveWindowWidth, horizontalPadding: Dp) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val windowClass = classifyWindowWidth(maxWidth)
        val hPadding = adaptiveHorizontalPadding(maxWidth)
        val innerModifier = if (windowClass == AdaptiveWindowWidth.COMPACT) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxWidth()
        }
        Box(modifier = innerModifier) {
            content(windowClass, hPadding)
        }
    }
}
