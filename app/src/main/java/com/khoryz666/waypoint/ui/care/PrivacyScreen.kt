package com.khoryz666.waypoint.ui.care

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.ChevronRightIcon
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.theme.Muted
import kotlinx.coroutines.launch

/** 15 Privacy: what stays on the phone, what AI/backup sends, and paths to nudge/export/delete. */
@Composable
fun PrivacyScreen(
    c: AppContainer,
    onBack: () -> Unit,
    onAiSettings: () -> Unit,
    onBackup: () -> Unit,
    onNudges: () -> Unit,
    onDataManage: () -> Unit,
    onMoreSettings: () -> Unit = {},
    onDailyClose: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var retryKey by remember { mutableIntStateOf(0) }
    val load by rememberSettingsLoad(c, retryKey)
    var actionError by remember { mutableStateOf<String?>(null) }
    val saveFailed = stringResource(R.string.k_save_failed)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.k_back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
            Text(
                stringResource(R.string.k_privacy_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        when (val state = load) {
            SettingsLoadState.Loading -> Text(
                stringResource(R.string.k_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            is SettingsLoadState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WpError(stringResource(R.string.k_privacy_load_error))
                WpOutlineButton(stringResource(R.string.k_retry), onClick = { retryKey++ })
            }
            is SettingsLoadState.Ready -> {
                val aiOn = state.settings.aiEnabled
                PrivacyCard(spacing = 4.dp) {
                    PrivacyHeading(stringResource(R.string.k_privacy_on_phone_title))
                    PrivacyBody(stringResource(R.string.k_privacy_on_phone_body))
                }
                PrivacyCard(spacing = 10.dp) {
                    PrivacyHeading(stringResource(R.string.k_privacy_deepseek_title))
                    PrivacyBody(stringResource(R.string.k_privacy_deepseek_body))
                    WpOutlineButton(
                        text = stringResource(if (aiOn) R.string.k_privacy_ai_off else R.string.k_privacy_ai_on),
                        onClick = {
                            if (aiOn) {
                                scope.launch {
                                    actionError = null
                                    runCatching { c.settings.update { it.copy(aiEnabled = false) } }
                                        .onFailure { actionError = saveFailed }
                                }
                            } else {
                                onAiSettings()
                            }
                        },
                    )
                }
                PrivacyCard(spacing = 10.dp) {
                    PrivacyHeading(stringResource(R.string.k_privacy_backup_title))
                    PrivacyBody(stringResource(R.string.k_privacy_backup_body))
                    WpOutlineButton(stringResource(R.string.k_privacy_backup_setup), onClick = onBackup)
                }
                PrivacyCard(spacing = 0.dp, paddingHorizontal = 20.dp, paddingVertical = 2.dp) {
                    PrivacyLinkRow(stringResource(R.string.k_privacy_nudges_row), onNudges, showHairline = true)
                    PrivacyLinkRow(stringResource(R.string.k_privacy_data_row), onDataManage, showHairline = true)
                    PrivacyLinkRow(stringResource(R.string.extra_more_settings), onMoreSettings, showHairline = true)
                    PrivacyLinkRow(stringResource(R.string.extra_end_of_day), onDailyClose, showHairline = false)
                }
                actionError?.let { WpError(it) }
                Text(
                    stringResource(R.string.k_privacy_rule9),
                    Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PrivacyCard(
    spacing: androidx.compose.ui.unit.Dp,
    paddingHorizontal: androidx.compose.ui.unit.Dp = 20.dp,
    paddingVertical: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
private fun PrivacyHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun PrivacyBody(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PrivacyLinkRow(text: String, onClick: () -> Unit, showHairline: Boolean) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Icon(ChevronRightIcon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        }
        if (showHairline) {
            com.khoryz666.waypoint.ui.design.WpHairline()
        }
    }
}
