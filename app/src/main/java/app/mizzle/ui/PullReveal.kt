package app.mizzle.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val PANEL = 88.dp

/**
 * Pull to refresh, Foyer style: the whole page slides down with the finger and uncovers the wordmark, a line
 * that draws across, and PULL TO REFRESH, RELEASE, REFRESHING and then the result.
 *
 * [status] is null when nothing is happening, otherwise the words to show while the page rests open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullPage(status: String?, busy: Boolean, onPull: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    val haptics = LocalHapticFeedback.current
    val past by remember { derivedStateOf { state.distanceFraction >= 1f } }
    // A tick as the pull reaches the point where letting go will refresh.
    LaunchedEffect(past) { if (past && status == null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    PullToRefreshBox(
        isRefreshing = status != null,
        onRefresh = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onPull()
        },
        modifier = modifier,
        state = state,
        indicator = { PullReveal(state, status ?: if (past) "RELEASE" else "PULL TO REFRESH", busy) },
    ) {
        Box(Modifier.fillMaxSize().offset { IntOffset(0, (state.distanceFraction * PANEL.toPx()).roundToInt()) }) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PullReveal(state: PullToRefreshState, label: String, busy: Boolean) {
    val visible by remember { derivedStateOf { state.distanceFraction > 0.01f } }
    if (!visible) return
    val top = WindowInsets.safeDrawing.getTop(LocalDensity.current)
    val fg = MaterialTheme.colorScheme.onBackground
    val accent = MaterialTheme.colorScheme.primary
    val sweep by rememberInfiniteTransition(label = "sweep").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sweep",
    )
    // Fixed to the bottom edge of what has been uncovered, so it slides in from above.
    Column(
        Modifier
            .fillMaxWidth()
            .height(PANEL)
            .offset { IntOffset(0, top + ((state.distanceFraction - 1f) * PANEL.toPx()).roundToInt()) }
            .graphicsLayer { alpha = ((state.distanceFraction - 0.25f) / 0.6f).coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val t = state.distanceFraction.coerceIn(0f, 1f)
        Text("MIZZLE", color = fg, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Light, letterSpacing = (4 + 10 * t).sp, maxLines = 1)
        Text(label, color = accent, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.4.sp, maxLines = 1)
        Canvas(Modifier.width(140.dp).height(2.dp)) {
            drawRect(fg.copy(alpha = 0.12f))
            val w = if (busy) size.width * 0.4f else size.width * t
            drawRect(accent, Offset(if (busy) (size.width - w) * sweep else 0f, 0f), Size(w, size.height))
        }
    }
}
