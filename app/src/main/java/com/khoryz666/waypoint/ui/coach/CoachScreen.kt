package com.khoryz666.waypoint.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.CoachMessage
import com.khoryz666.waypoint.domain.CoachKind
import com.khoryz666.waypoint.domain.CoachQuestion
import com.khoryz666.waypoint.domain.CoachRole
import com.khoryz666.waypoint.domain.CoachSuggestion
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.ui.design.ArrowUpIcon
import com.khoryz666.waypoint.ui.design.LockIcon
import com.khoryz666.waypoint.ui.design.NavRouteIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpInkButton
import com.khoryz666.waypoint.ui.design.WpMuted
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.ControlOutline
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.theme.SurfaceWhite

/** 09 Coach: Room conversation, local findings without AI, optional DeepSeek wording, typed changes. */
@Composable
fun CoachScreen(
    vm: CoachViewModel,
    onAiSettings: () -> Unit,
    onHardDay: () -> Unit,
    onOpenReview: () -> Unit = {},
) {
    val state by vm.state.collectAsState()
    val hardDayTick by vm.hardDayTick.collectAsState()
    val scroll = rememberScrollState()
    val primarySuggestionId = remember(state.messages) {
        state.messages.lastOrNull { it.role != CoachRole.USER && it.kind == CoachKind.SUGGESTION && it.accepted == null }?.id
    }

    LaunchedEffect(hardDayTick) {
        if (hardDayTick > 0) onHardDay()
    }
    LaunchedEffect(state.messages.size) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 20.dp, bottom = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.d_coach_title),
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onAiSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    LockIcon,
                    contentDescription = stringResource(R.string.d_coach_privacy),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            when {
                state.loading -> Text(stringResource(R.string.d_coach_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
                state.loadError -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpError(stringResource(R.string.d_coach_load_error))
                    WpOutlineButton(stringResource(R.string.d_retry), onClick = vm::retry)
                }
                state.messages.isEmpty() -> WpMuted(stringResource(R.string.d_coach_empty))
                else -> state.messages.forEach { msg ->
                    CoachMessageItem(
                        msg = msg,
                        logLabel = if (msg.refs.isNotEmpty()) stringResource(R.string.d_coach_your_log, vm.logRange(msg.createdAt)) else null,
                        primary = msg.id == primarySuggestionId,
                        onOpenReview = onOpenReview,
                        onAccept = { vm.acceptSuggestion(msg) },
                        onDisagree = { vm.disagree(msg) },
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.error?.let { WpErrorRow(errorText(it)) }
            if (state.aiOn) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = state.input,
                        onValueChange = vm::setInput,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Normal,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceWhite)
                            .border(1.dp, ControlOutline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (state.input.isEmpty()) {
                                    Text(
                                        stringResource(R.string.d_coach_ask_placeholder),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                        color = Muted,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    val canSend = state.input.isNotBlank() && !state.sending
                    Box(
                        Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (canSend) Ink else Ink.copy(alpha = 0.4f))
                            .clickable(enabled = canSend, role = Role.Button, onClick = vm::send),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            ArrowUpIcon,
                            contentDescription = stringResource(R.string.d_coach_send),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Text(
                    stringResource(R.string.d_coach_ai_note),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Muted,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(
                    stringResource(R.string.d_coach_questions_title),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
                QuestionChip(stringResource(R.string.d_coach_q_on_track), state.sending) {
                    vm.ask(CoachQuestion.ON_TRACK, it)
                }
                QuestionChip(stringResource(R.string.d_coach_q_got_in_way), state.sending) {
                    vm.ask(CoachQuestion.WHAT_GOT_IN_WAY, it)
                }
                QuestionChip(stringResource(R.string.d_coach_q_change), state.sending) {
                    vm.ask(CoachQuestion.WHAT_TO_CHANGE, it)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(R.string.extra_weekly_review),
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onOpenReview)
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Text(
                    stringResource(R.string.d_coach_hard_day),
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onHardDay)
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
        }
    }
}

@Composable
private fun QuestionChip(label: String, busy: Boolean, onAsk: (String) -> Unit) {
    WpOutlineButton(label, onClick = { onAsk(label) }, enabled = !busy)
}

@Composable
private fun CoachMessageItem(
    msg: CoachMessage,
    logLabel: String?,
    primary: Boolean,
    onOpenReview: () -> Unit,
    onAccept: () -> Unit,
    onDisagree: () -> Unit,
) {
    when {
        msg.role == CoachRole.USER && msg.kind == CoachKind.DISAGREEMENT -> UserBubble(stringResource(R.string.d_coach_disagree))
        msg.role == CoachRole.USER -> UserBubble(msg.text)
        msg.kind == CoachKind.SUGGESTION -> {
            if (msg.accepted == null) {
                val (_, visible) = CoachSuggestion.decode(msg.text)
                WpCard(padding = 20.dp) {
                    Text(
                        stringResource(R.string.d_coach_try_this),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Muted,
                    )
                    Text(visible, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (primary) {
                            WpPrimaryButton(stringResource(R.string.d_coach_add_it), onClick = onAccept, modifier = Modifier.weight(1f))
                        } else {
                            WpInkButton(stringResource(R.string.d_coach_add_it), onClick = onAccept, modifier = Modifier.weight(1f))
                        }
                        WpOutlineButton(stringResource(R.string.d_coach_disagree), onClick = onDisagree, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        else -> {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextParts(msg.text)
                if (logLabel != null) {
                    LogLinkRow(logLabel, onOpenReview)
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier
                .widthIn(max = 270.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp))
                .background(Ink)
                .padding(horizontal = 17.dp, vertical = 13.dp),
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp), color = Color.White)
        }
    }
}

@Composable
private fun TextParts(text: String) {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val headline = lines.firstOrNull().orEmpty()
    val body = lines.drop(1)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (body.isEmpty()) {
            Text(headline, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp))
        } else {
            Text(headline, style = MaterialTheme.typography.headlineSmall)
            body.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp))
            }
        }
    }
}

@Composable
private fun LogLinkRow(label: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        WpHairline()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(NavRouteIcon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        WpHairline()
    }
}

@Composable
private fun errorText(error: AiError): String = stringResource(
    when (error) {
        AiError.NO_KEY -> R.string.d_err_no_key
        AiError.INVALID_KEY -> R.string.d_err_invalid_key
        AiError.RATE_LIMIT -> R.string.d_err_rate_limit
        AiError.NETWORK -> R.string.d_err_network
        AiError.BAD_RESPONSE -> R.string.d_err_bad_response
    },
)
