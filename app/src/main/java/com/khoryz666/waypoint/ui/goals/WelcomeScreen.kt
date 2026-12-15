package com.khoryz666.waypoint.ui.goals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Accent
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.OnInk

/** 01 Welcome: first run only; the orchestrator sends people with onboarded=true to Today. */
@Composable
fun WelcomeScreen(onChooseGoal: () -> Unit, onRestore: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 20.dp),
    ) {
        Text(
            stringResource(R.string.j_welcome_brand),
            color = Color.White,
            fontSize = 18.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(22.dp))
        WelcomeRouteGraphic(Modifier.fillMaxWidth().height(250.dp))
        Spacer(Modifier.height(22.dp))
        Text(
            stringResource(R.string.j_welcome_headline),
            style = MaterialTheme.typography.displayLarge,
            color = Color.White,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.j_welcome_sub),
            style = MaterialTheme.typography.bodyLarge,
            color = OnInk,
        )
        Spacer(Modifier.height(36.dp))
        WpPrimaryButton(stringResource(R.string.j_choose_goal), onChooseGoal)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onRestore),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.j_restore_backup), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.j_no_account_ai_optional),
            Modifier.fillMaxWidth(),
            color = OnInk,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

/** The winding route from the approved wireframe, drawn at its 342 x 250 viewBox. */
@Composable
private fun WelcomeRouteGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 342f
        val sy = size.height / 250f
        fun x(v: Float) = v * sx
        fun y(v: Float) = v * sy
        val path = Path().apply {
            moveTo(x(28f), y(232f))
            cubicTo(x(28f), y(168f), x(150f), y(206f), x(150f), y(142f))
            cubicTo(x(150f), y(78f), x(300f), y(120f), x(300f), y(34f))
        }
        drawPath(
            path,
            color = Color(0xFF6E76A6),
            style = Stroke(
                width = 2f * minOf(sx, sy),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * sx, 8f * sx)),
            ),
        )
        val solid = Path().apply {
            moveTo(x(28f), y(232f))
            cubicTo(x(28f), y(168f), x(150f), y(206f), x(150f), y(142f))
        }
        drawPath(solid, color = Color.White, style = Stroke(width = 2.5f * minOf(sx, sy), cap = StrokeCap.Round))
        drawCircle(Color.White, 6f * minOf(sx, sy), Offset(x(28f), y(232f)))
        drawCircle(Color.White, 6f * minOf(sx, sy), Offset(x(88f), y(184f)))
        drawCircle(Accent, 13f * minOf(sx, sy), Offset(x(150f), y(142f)))
        drawCircle(Color(0xFF14193A), 5f * minOf(sx, sy), Offset(x(232f), y(106f)))
        drawCircle(Color(0xFF8F97C2), 5f * minOf(sx, sy), Offset(x(232f), y(106f)), style = Stroke(2f * minOf(sx, sy)))
        drawCircle(Color(0xFF14193A), 8f * minOf(sx, sy), Offset(x(300f), y(34f)))
        drawCircle(Color.White, 8f * minOf(sx, sy), Offset(x(300f), y(34f)), style = Stroke(2.5f * minOf(sx, sy)))
    }
}
