package com.khoryz666.waypoint.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ReviewDraft
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.WeekRow
import com.khoryz666.waypoint.domain.formatReviewDate
import com.khoryz666.waypoint.domain.formatWeekRange
import com.khoryz666.waypoint.domain.reviewHeadline
import com.khoryz666.waypoint.domain.shortWeekday
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpMuted
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.AccentTint
import com.khoryz666.waypoint.ui.theme.ControlOutline
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.Muted

/** 10 Review: the real week from Room, local or AI draft, editable before save. */
@Composable
fun ReviewV4Screen(
    vm: ReviewV4ViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit = {},
) {
    val state by vm.state.collectAsState()
    val loaded = state.loaded
    val lang = state.lang

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 12.dp),
    ) {
        when {
            state.loading -> {
                BackHeader(onBack, "", lang)
                Text(
                    stringResource(R.string.d_review_loading),
                    Modifier.padding(top = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
            state.loadError -> {
                BackHeader(onBack, "", lang)
                Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpError(stringResource(R.string.d_review_load_error))
                    WpOutlineButton(stringResource(R.string.d_retry), onClick = vm::retry)
                }
            }
            loaded != null -> {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    BackHeader(onBack, formatWeekRange(loaded.weekStart, loaded.weekEnd, lang), lang)
                    Text(
                        reviewHeadline(loaded.summary.stepsDone, loaded.summary.stepsPlanned, lang),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    WeekTable(loaded, lang)
                    val date = state.writtenAt?.let { formatReviewDate(it, lang) }.orEmpty()
                    WpMuted(
                        if (loaded.writtenBy == ReviewSource.AI) stringResource(R.string.d_review_written_ai, date)
                        else stringResource(R.string.d_review_written_local, date),
                    )
                    loaded.aiError?.let { WpErrorRow(errorText(it)) }
                    state.saveError.let { if (it) WpError(stringResource(R.string.d_review_save_error)) }
                    if (loaded.thin) {
                        val thinText = if (loaded.thinMessage.isBlank()) stringResource(R.string.d_review_thin) else loaded.thinMessage
                        Text(
                            thinText,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        ReviewSections(
                            draft = state.draft,
                            editing = state.editing,
                            onWhatWorked = vm::setWhatWorked,
                            onWhatGotInWay = vm::setWhatGotInWay,
                            onChange = vm::setChange,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WpPrimaryButton(
                        stringResource(R.string.d_review_use_this),
                        onClick = { vm.useThis(onDone) },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                    WpOutlineButton(
                        stringResource(if (state.editing) R.string.d_review_cancel else R.string.d_review_edit),
                        onClick = vm::toggleEdit,
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BackHeader(onBack: () -> Unit, range: String, lang: Lang) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                BackIcon,
                contentDescription = stringResource(R.string.d_review_back),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp),
            )
        }
        if (range.isNotEmpty()) {
            Text(
                range,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
                color = Muted,
            )
        }
    }
}

@Composable
private fun WeekTable(loaded: ReviewV4Loaded, lang: Lang) {
    val s = loaded.summary
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TableHeader(stringResource(R.string.d_review_day), 0.18f, TextAlign.Start)
            TableHeader(stringResource(R.string.d_review_step), 0.24f, TextAlign.Start)
            TableHeader(stringResource(R.string.d_review_focus), 0.24f, TextAlign.End)
            TableHeader(stringResource(R.string.d_review_slept), 0.34f, TextAlign.End)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(ControlOutline))
        s.rows.forEach { row -> DayRow(row, lang) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.d_review_week), Modifier.weight(0.18f), style = weekCellBold(), color = Ink)
            Text(
                stringResource(R.string.d_review_steps_of, s.stepsDone, s.stepsPlanned),
                Modifier.weight(0.24f),
                style = weekCellBold(),
                color = Ink,
            )
            Text(
                tableDuration(s.focusMin),
                Modifier.weight(0.24f),
                style = weekCellBold(),
                color = Ink,
                textAlign = TextAlign.End,
            )
            Text(
                s.sleepAvgMin?.let { tableAverage(it) } ?: stringResource(R.string.d_review_dash),
                Modifier.weight(0.34f),
                style = weekCellBold(),
                color = Ink,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun RowScope.TableHeader(label: String, weight: Float, align: TextAlign) {
    Text(
        label,
        Modifier.weight(weight).padding(horizontal = 10.dp),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        color = Muted,
        textAlign = align,
    )
}

@Composable
private fun DayRow(row: WeekRow, lang: Lang) {
    val missed = row.status == "missed"
    val bg = if (missed) AccentTint else androidx.compose.ui.graphics.Color.Transparent
    val status = when (row.status) {
        "done" -> stringResource(R.string.d_review_done)
        "missed" -> stringResource(R.string.d_review_missed)
        else -> stringResource(R.string.d_review_free)
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(bg).padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shortWeekday(row.date, lang),
                Modifier.weight(0.18f),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = Ink,
            )
            Text(
                status,
                Modifier.weight(0.24f),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = if (missed) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (missed) Ink else Muted,
            )
            Text(
                tableDuration(row.focusMin),
                Modifier.weight(0.24f),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                color = Ink,
                textAlign = TextAlign.End,
            )
            Text(
                row.sleepMin?.let { tableDuration(it) } ?: stringResource(R.string.d_review_dash),
                Modifier.weight(0.34f),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = if (missed) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = Ink,
                textAlign = TextAlign.End,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
    }
}

@Composable
private fun weekCellBold() = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun ReviewSections(
    draft: ReviewDraft,
    editing: Boolean,
    onWhatWorked: (String) -> Unit,
    onWhatGotInWay: (String) -> Unit,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionText(
            title = stringResource(R.string.d_review_what_worked),
            value = draft.whatWorked,
            editing = editing,
            big = false,
            onChange = onWhatWorked,
        )
        SectionText(
            title = stringResource(R.string.d_review_what_got_in_way),
            value = draft.whatGotInWay,
            editing = editing,
            big = false,
            onChange = onWhatGotInWay,
        )
    }
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionText(
                title = stringResource(R.string.d_review_this_week),
                value = draft.change,
                editing = editing,
                big = true,
                onChange = onChange,
            )
        }
    }
}

@Composable
private fun SectionText(
    title: String,
    value: String,
    editing: Boolean,
    big: Boolean,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = Muted,
        )
        if (editing) {
            WpField(
                value = value,
                onValueChange = onChange,
                placeholder = "",
                singleLine = false,
                minHeight = 56.dp,
            )
        } else {
            Text(
                value,
                style = if (big) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp)
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun tableDuration(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    val h = m / 60
    val rest = m % 60
    return when {
        m < 60 -> stringResource(R.string.d_review_minutes, m)
        rest == 0 -> stringResource(R.string.d_review_hours, h)
        else -> stringResource(R.string.d_review_hours_minutes, h, rest)
    }
}

@Composable
private fun tableAverage(minutes: Int): String = stringResource(R.string.d_review_avg, tableDuration(minutes))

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
