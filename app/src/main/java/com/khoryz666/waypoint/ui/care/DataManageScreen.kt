package com.khoryz666.waypoint.ui.care

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.BuildConfig
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.ConfirmDialog
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpMuted
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import kotlinx.coroutines.launch

/** Export everything or delete everything (15-Privacy / rule 9). */
@Composable
fun DataManageScreen(
    c: AppContainer,
    onBack: () -> Unit,
    onDeleted: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val exportFailed = stringResource(R.string.k_export_failed)
    val deleteFailed = stringResource(R.string.k_delete_failed)
    val chooserTitle = stringResource(R.string.k_export_chooser)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.k_back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
            Text(
                stringResource(R.string.k_data_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            stringResource(R.string.k_privacy_rule9),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WpCard {
            WpMuted(stringResource(R.string.k_export_hint))
            WpPrimaryButton(
                text = stringResource(R.string.k_export_button),
                enabled = !busy,
                onClick = {
                    if (!busy) {
                        scope.launch {
                            busy = true
                            error = null
                            runCatching {
                                val file = LocalData.export(context, c.db, c.clock, BuildConfig.VERSION_NAME)
                                val send = LocalData.shareIntent(context, file)
                                context.startActivity(Intent.createChooser(send, chooserTitle))
                            }.onFailure { error = exportFailed }
                            busy = false
                        }
                    }
                },
            )
        }
        WpCard {
            WpMuted(stringResource(R.string.k_delete_body))
            WpOutlineButton(
                text = if (busy) stringResource(R.string.k_deleting) else stringResource(R.string.k_delete_button),
                enabled = !busy,
                onClick = { confirmDelete = true },
            )
        }
        if (busy) WpMuted(stringResource(R.string.k_loading))
        error?.let { WpError(it) }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.k_delete_title),
            text = stringResource(R.string.k_delete_body),
            confirm = stringResource(R.string.k_delete_confirm),
            onDismiss = { confirmDelete = false },
        ) {
            confirmDelete = false
            scope.launch {
                busy = true
                error = null
                runCatching { LocalData.deleteEverything(context, c.db, c.settings) }
                    .onSuccess { onDeleted() }
                    .onFailure { error = deleteFailed }
                busy = false
            }
        }
    }
}
