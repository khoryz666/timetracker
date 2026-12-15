package com.khoryz666.waypoint.ui.care

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.domain.CareRegion
import com.khoryz666.waypoint.domain.CareRegionDetector
import com.khoryz666.waypoint.domain.CareRepository
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.ChatIcon
import com.khoryz666.waypoint.ui.design.ChevronRightIcon
import com.khoryz666.waypoint.ui.design.PersonIcon
import com.khoryz666.waypoint.ui.design.PhoneIcon
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpInkButton
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** 12 HardDay: fixed local copy, offline help, trusted contact and resting the step. */
@Composable
fun HardDayScreen(
    c: AppContainer,
    message: String? = null,
    onBack: () -> Unit,
    onRest: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var retryKey by remember { mutableIntStateOf(0) }
    val load by rememberSettingsLoad(c, retryKey)
    val settings = (load as? SettingsLoadState.Ready)?.settings ?: Settings()
    val region = remember {
        val network = runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            @Suppress("MissingPermission") tm?.networkCountryIso
        }.getOrNull().orEmpty()
        CareRegionDetector.detect(Locale.getDefault().country, network.takeIf { it.isNotBlank() })
    }
    val repo = remember(c) { CareRepository(c.db, c.settings, c.clock) }
    val res = context.resources
    val bubble = message?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.k_hard_day_default_message)
    val selectContact = stringResource(R.string.k_hard_day_message_choose)
    val contactLabel = settings.trustedContactNumber?.let { number ->
        val name = settings.trustedContactName?.takeIf { it.isNotBlank() } ?: number
        stringResource(R.string.k_hard_day_message_contact, name)
    } ?: selectContact
    val pickFailed = stringResource(R.string.k_hard_day_contact_pick_failed)
    val noMessaging = stringResource(R.string.k_hard_day_no_messaging_app)
    val noPhone = stringResource(R.string.k_hard_day_no_phone_app)
    val noBrowser = stringResource(R.string.k_hard_day_no_browser)
    val noteFailed = stringResource(R.string.k_hard_day_note_failed)
    val restFailed = stringResource(R.string.k_hard_day_rest_failed)

    var error by remember { mutableStateOf<String?>(null) }
    var writing by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun openSms(number: String) {
        try {
            context.startActivity(CareContacts.smsIntent(number))
        } catch (e: ActivityNotFoundException) {
            error = noMessaging
        }
    }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val picked = withContext(Dispatchers.IO) { CareContacts.readPickedContact(context, uri) }
            if (picked == null) {
                error = pickFailed
            } else {
                repo.saveTrustedContact(picked.name, picked.number)
                error = null
                openSms(picked.number)
            }
        }
    }

    fun chooseOrMessage() {
        if (settings.trustedContactNumber != null) {
            openSms(settings.trustedContactNumber!!)
        } else {
            try {
                contactPicker.launch(CareContacts.pickContactIntent())
            } catch (e: ActivityNotFoundException) {
                error = pickFailed
            }
        }
    }

    fun dial(number: String) {
        try {
            context.startActivity(CareContacts.dialIntent(number))
        } catch (e: ActivityNotFoundException) {
            error = noPhone
        }
    }

    fun openHelpline() {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CareSupport.findAHelplineUrl(res))))
        } catch (e: ActivityNotFoundException) {
            error = noBrowser
        }
    }

    fun restToday() {
        if (busy) return
        scope.launch {
            busy = true
            error = null
            runCatching { repo.restToday() }
                .onSuccess {
                    busy = false
                    onRest()
                }
                .onFailure {
                    busy = false
                    error = restFailed
                }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(BackIcon, contentDescription = stringResource(R.string.k_back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                }
                Text(
                    stringResource(R.string.k_hard_day_back_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .widthIn(max = 270.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp))
                        .background(Ink)
                        .padding(horizontal = 17.dp, vertical = 13.dp),
                ) {
                    Text(bubble, style = MaterialTheme.typography.bodyLarge.copy(color = Color.White))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.k_hard_day_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                )
                Text(
                    CareSupport.hardDayBody(settings.aiEnabled, res),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) {
                HardDayRow(
                    icon = PersonIcon,
                    title = contactLabel,
                    subtitle = stringResource(R.string.k_hard_day_message_sub),
                    onClick = ::chooseOrMessage,
                    last = false,
                )
                if (region == CareRegion.MALAYSIA) {
                    val contacts = CareSupport.crisisContacts(region, res)
                    val befriender = contacts.first()
                    HardDayRow(
                        icon = PhoneIcon,
                        title = stringResource(R.string.k_hard_day_call_befrienders),
                        subtitle = befriender.detail,
                        onClick = { dial(befriender.number) },
                        last = false,
                    )
                } else {
                    HardDayRow(
                        icon = PhoneIcon,
                        title = stringResource(R.string.k_hard_day_find_helpline),
                        subtitle = CareSupport.findAHelplineUrl(res),
                        onClick = ::openHelpline,
                        last = false,
                    )
                }
                HardDayRow(
                    icon = ChatIcon,
                    title = stringResource(R.string.k_hard_day_keep_writing),
                    subtitle = stringResource(R.string.k_hard_day_private_note),
                    onClick = {
                        writing = !writing
                        saved = false
                        error = null
                    },
                    last = true,
                )
            }
            if (writing) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = stringResource(R.string.k_hard_day_note_hint),
                        singleLine = false,
                        minHeight = 110.dp,
                    )
                    WpPrimaryButton(
                        text = stringResource(R.string.k_save),
                        enabled = note.isNotBlank() && !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                runCatching { repo.savePrivateNote(note) }
                                    .onSuccess {
                                        busy = false
                                        note = ""
                                        saved = true
                                    }
                                    .onFailure {
                                        busy = false
                                        error = noteFailed
                                    }
                            }
                        },
                    )
                    if (saved) {
                        Text(
                            stringResource(R.string.k_saved_on_phone),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            Text(
                CareSupport.dangerLine(region, res),
                modifier = if (region == CareRegion.MALAYSIA) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { dial(res.getString(R.string.k_crisis_emergency_number)) }
                        .padding(vertical = 12.dp)
                } else {
                    Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (load is SettingsLoadState.Loading) {
                Text(
                    stringResource(R.string.k_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (load is SettingsLoadState.Failed) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpError(stringResource(R.string.k_load_error))
                    WpOutlineButton(stringResource(R.string.k_retry), onClick = { retryKey++ })
                }
            }
            error?.let { WpError(it) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            WpInkButton(
                text = stringResource(R.string.k_hard_day_rest_today),
                enabled = !busy,
                onClick = ::restToday,
            )
            Text(
                stringResource(R.string.k_hard_day_rest_hint),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HardDayRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    last: Boolean,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(ChevronRightIcon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        }
        if (!last) WpHairline()
    }
}
