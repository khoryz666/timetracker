package com.khoryz666.waypoint.ui.log

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.ui.AttachIcon
import com.khoryz666.waypoint.ui.CameraIcon
import com.khoryz666.waypoint.ui.DateDialog
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.design.ArrowUpIcon
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.theme.Ground
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.theme.SurfaceWhite
import java.io.File
import java.time.format.DateTimeFormatter

/** 05 Log: local parser first, save + Undo when confident, editable confirm card otherwise. */
@Composable
fun LogScreen(vm: LogViewModel, onBack: (() -> Unit)? = null, onHardDay: (() -> Unit)? = null) {
    val state by vm.state.collectAsState()
    LaunchedEffect(onHardDay) { onHardDay?.let(vm::setHardDayListener) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(7)) { picked ->
        if (picked.isNotEmpty()) vm.addImages(picked)
    }
    var shot by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        shot?.takeIf { saved }?.let { vm.addImages(listOf(it)) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(BackIcon, contentDescription = stringResource(R.string.a_back), tint = Ink, modifier = Modifier.size(22.dp))
                }
            }
            Text(stringResource(R.string.a_log_title), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceWhite)
                    .border(2.dp, Ink, RoundedCornerShape(16.dp))
                    .padding(start = 18.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = state.input,
                    onValueChange = vm::setInput,
                    singleLine = false,
                    maxLines = 4,
                    textStyle = TextStyle(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, fontSize = 18.sp, color = Ink, fontWeight = FontWeight.Normal),
                    cursorBrush = SolidColor(Ink),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (state.input.isEmpty()) {
                                Text(stringResource(R.string.a_log_placeholder), color = Muted, fontSize = 18.sp)
                            }
                            inner()
                        }
                    },
                )
                IconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = state.images.size < 7,
                ) { Icon(AttachIcon, contentDescription = stringResource(R.string.a_log_attach), tint = Ink, modifier = Modifier.size(22.dp)) }
                IconButton(
                    onClick = { cameraFile(context).also { shot = it }.let(camera::launch) },
                    enabled = state.images.size < 7,
                ) { Icon(CameraIcon, contentDescription = stringResource(R.string.a_log_camera), tint = Ink, modifier = Modifier.size(22.dp)) }
            }
            val canSubmit = (state.input.isNotBlank() || state.images.isNotEmpty()) && !state.busy
            Box(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (canSubmit) Ink else Ink.copy(alpha = 0.4f))
                    .clickable(enabled = canSubmit, role = Role.Button, onClick = vm::submit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ArrowUpIcon, contentDescription = stringResource(R.string.a_log_read), tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }

        if (state.images.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.a_log_images, state.images.size), style = MaterialTheme.typography.bodyMedium, color = Ink)
                Text(
                    stringResource(R.string.a_log_remove_images),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = vm::removeImages).padding(vertical = 12.dp),
                )
            }
        }

        if (state.busy) {
            Text(stringResource(R.string.a_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
        }

        state.error?.let { error ->
            if (state.card == null) WpErrorRow(logErrorText(error))
        }

        state.saved?.let {
            WpCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.a_saved), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    WpOutlineButton(stringResource(R.string.a_undo), onClick = vm::undo, enabled = !state.busy, modifier = Modifier.width(120.dp))
                }
            }
        }

        state.card?.let { card ->
            WpCard(padding = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.a_log_is_this_right), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.a_log_not_saved), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                if (state.aiLoading) {
                    Text(stringResource(R.string.f_ai_loading), style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                TypeTabs(selected = card.type, onPick = vm::setCardType)
                when (card.type) {
                    EntryType.GOAL -> ConfirmField(stringResource(R.string.a_log_title_field), card.title, { v -> vm.updateCard { it.copy(title = v) } })
                    EntryType.FOCUS -> {
                        ConfirmField(stringResource(R.string.a_log_minutes), card.minutes, { v -> vm.updateCard { it.copy(minutes = v) } }, KeyboardType.Number)
                        ConfirmField(stringResource(R.string.a_log_focus_goal), card.title, { v -> vm.updateCard { it.copy(title = v) } })
                    }
                    EntryType.SPENDING -> {
                        ConfirmField(stringResource(R.string.a_log_amount, currencyDisplay(state.currency, LocalConfiguration.current.locales[0])), card.amount, { v -> vm.updateCard { it.copy(amount = v) } }, KeyboardType.Decimal)
                        ConfirmField(stringResource(R.string.a_log_note), card.note, { v -> vm.updateCard { it.copy(note = v) } })
                        DayField(card, state.today, vm::setCardDate)
                    }
                    EntryType.SLEEP -> {
                        ConfirmField(stringResource(R.string.a_log_bed), card.bed, { v -> vm.updateCard { it.copy(bed = v) } })
                        ConfirmField(stringResource(R.string.a_log_wake), card.wake, { v -> vm.updateCard { it.copy(wake = v) } })
                        ConfirmField(stringResource(R.string.a_log_sleep_minutes), card.minutes, { v -> vm.updateCard { it.copy(minutes = v) } }, KeyboardType.Number)
                        DayField(card, state.today, vm::setCardDate)
                    }
                }
                state.error?.let { WpErrorRow(logErrorText(it)) }
                state.aiError?.let { WpErrorRow(aiErrorText(it)) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpPrimaryButton(stringResource(R.string.a_save), onClick = vm::saveCard, enabled = !state.busy, modifier = Modifier.weight(1f))
                    WpOutlineButton(stringResource(R.string.a_discard), onClick = vm::discardCard, modifier = Modifier.weight(1f))
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.a_log_try), style = MaterialTheme.typography.bodyMedium, color = Muted)
            listOf(R.string.a_log_try_sleep, R.string.a_log_try_focus, R.string.a_log_try_spend).forEach { res ->
                val example = stringResource(res)
                Text(
                    example,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { vm.setInput(example) }
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun TypeTabs(selected: EntryType, onPick: (EntryType) -> Unit) {
    val tabs = listOf(
        EntryType.GOAL to R.string.a_log_goal,
        EntryType.FOCUS to R.string.a_log_focus,
        EntryType.SPENDING to R.string.a_log_spending,
        EntryType.SLEEP to R.string.a_log_sleep,
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { (type, label) ->
            val active = type == selected
            Box(
                Modifier
                    .weight(if (active) 1.35f else 1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Ink else MaterialTheme.colorScheme.background)
                    .clickable(role = Role.Tab) { onPick(type) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label),
                    color = if (active) Color.White else Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ConfirmField(label: String, value: String, onChange: (String) -> Unit, keyboardType: KeyboardType = KeyboardType.Text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Muted)
        Box(
            Modifier
                .width(170.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ground)
                .border(1.dp, Line, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink, textAlign = TextAlign.End),
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DayField(card: LogConfirm, today: java.time.LocalDate, onChange: (java.time.LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val displayed = if (card.date == today) stringResource(R.string.a_today_word) else DateTimeFormatter.ofPattern("MMM d", locale).format(card.date)
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.a_log_day), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Muted)
        Box(
            Modifier
                .width(170.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ground)
                .border(1.dp, Line, RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(displayed, style = MaterialTheme.typography.titleSmall, color = Ink)
        }
    }
    if (open) {
        DateDialog(initial = card.date, onDismiss = { open = false }, onPick = { onChange(it); open = false })
    }
}

@Composable
private fun logErrorText(error: LogError): String = stringResource(
    when (error) {
        LogError.TITLE -> R.string.a_log_error_title
        LogError.TITLE_LONG -> R.string.a_log_error_title_long
        LogError.GOAL -> R.string.a_log_error_goal
        LogError.MINUTES -> R.string.a_log_error_minutes
        LogError.AMOUNT -> R.string.a_log_error_amount
        LogError.SLEEP -> R.string.a_log_error_sleep
        LogError.BED_WAKE -> R.string.a_log_error_bed_wake
        LogError.DATE -> R.string.a_log_error_date
        LogError.SAVE_FAILED -> R.string.a_error_generic
    },
)

@Composable
private fun aiErrorText(error: AiError): String = stringResource(
    when (error) {
        AiError.NO_KEY -> R.string.f_ai_error_no_key
        AiError.INVALID_KEY -> R.string.f_ai_error_invalid_key
        AiError.RATE_LIMIT -> R.string.f_ai_error_rate_limit
        AiError.NETWORK -> R.string.f_ai_error_network
        AiError.BAD_RESPONSE -> R.string.f_ai_error_bad_response
    },
)

private fun cameraFile(context: Context): Uri {
    val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}
