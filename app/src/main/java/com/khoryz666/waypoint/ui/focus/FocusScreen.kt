package com.khoryz666.waypoint.ui.focus

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.formatElapsed
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.PhoneIcon
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Accent
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.OnInk

/** 06 Focus: ink screen with elapsed time from Room, step title and proof, Finish / Stop. */
@Composable
fun FocusScreen(vm: FocusViewModel, onBack: () -> Unit, onFinished: (Long) -> Unit) {
    val state by vm.state.collectAsState()
    val elapsed = formatElapsed(state.elapsedMs)
    // Light status bar icons on the dark screen, restored when leaving.
    val view = LocalView.current
    DisposableEffect(view) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val wasLight = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = false
        onDispose { wasLight?.let { bars.isAppearanceLightStatusBars = it } }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val bottomGap = (maxHeight - 520.dp).coerceAtLeast(48.dp)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.a_back), tint = Color.White, modifier = Modifier.size(22.dp))
            }
            if (!state.loading && !state.notFound && !state.error) {
                Text(
                    stringResource(R.string.a_today_step_of, state.index, state.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = OnInk,
                )
            }
        }
        when {
            state.loading -> Text(
                stringResource(R.string.a_loading),
                color = OnInk,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 48.dp),
            )
            state.notFound || state.error -> Text(
                stringResource(if (state.notFound) R.string.a_focus_not_found else R.string.a_focus_error),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 48.dp),
            )
            else -> {
                Column {
                    Column(Modifier.padding(top = 72.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            elapsed,
                            color = Color.White,
                            fontSize = 92.sp,
                            lineHeight = 92.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-4.6).sp,
                        )
                        val progress = (state.elapsedMs.toFloat() / (state.targetMinutes * 60_000f)).coerceIn(0f, 1f)
                        ProgressLine(progress = progress, description = stringResource(R.string.a_focus_elapsed, elapsed))
                    }
                    Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            state.title,
                            color = Color.White,
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.7).sp,
                        )
                        if (state.proof.isNotBlank()) {
                            Text(state.proof, color = OnInk, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(bottomGap))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            Icon(PhoneIcon, contentDescription = null, tint = OnInk, modifier = Modifier.size(22.dp))
                            Text(stringResource(R.string.a_focus_phone), color = OnInk, style = MaterialTheme.typography.bodyLarge)
                        }
                        WpPrimaryButton(
                            stringResource(R.string.a_focus_finished),
                            onClick = { vm.stopAndThen { onFinished(state.stepId) } },
                        )
                        val keepMin = (state.elapsedMs / 60_000L).toInt()
                        Text(
                            stringResource(R.string.a_focus_stop_keep, keepMin),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button) { vm.stopAndThen { onFinished(state.stepId) } }
                                .padding(vertical = 13.dp),
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProgressLine(progress: Float, description: String) {
    val rail = Color(0xFF3B4274)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(18.dp)
            .semantics { contentDescription = description },
    ) {
        val cy = size.height / 2f
        val radius = 9.dp.toPx()
        val start = radius
        val end = size.width - radius
        val x = start + (end - start) * progress.coerceIn(0f, 1f)
        drawLine(rail, Offset(start, cy), Offset(end, cy), strokeWidth = 2.dp.toPx())
        drawLine(Color.White, Offset(start, cy), Offset(x, cy), strokeWidth = 2.dp.toPx())
        drawCircle(Accent, radius = radius, center = Offset(x, cy))
    }
}
