package com.khoryz666.waypoint.ui.goals

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.ProofKind
import com.khoryz666.waypoint.domain.nextStep
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpInkButton
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.theme.AccentTint
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.SurfaceWhite
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File

private val ProofStage = Color(0xFFCDD3E6)

private sealed interface ProofUnitsLoad {
    data object Loading : ProofUnitsLoad
    data object Failed : ProofUnitsLoad
    data class Ready(val units: List<TrackUnit>) : ProofUnitsLoad
}

/** 07 Proof: photo, file, link or one written line; none is required. Ends with Done for today. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProofScreen(
    c: AppContainer,
    stepId: Long,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val vm: GoalViewModel = viewModel { GoalViewModel(c) }
    val settings by vm.settings.collectAsState()
    val busy by vm.busy.collectAsState()
    val vmError by vm.error.collectAsState()
    val genericError = stringResource(R.string.a_error_generic)
    var retryKey by remember { mutableStateOf(0) }
    val unitsLoad by remember(c, retryKey) {
        c.db.units().observeAll()
            .map<List<TrackUnit>, ProofUnitsLoad> { ProofUnitsLoad.Ready(it) }
            .catch { emit(ProofUnitsLoad.Failed) }
    }.collectAsState(initial = ProofUnitsLoad.Loading)
    val units = (unitsLoad as? ProofUnitsLoad.Ready)?.units.orEmpty()
    val step = units.find { it.id == stepId }
    val siblings = remember(units, step?.trackId) {
        step?.trackId?.let { id -> units.filter { it.trackId == id }.sortedBy { it.order } }.orEmpty()
    }
    val index = siblings.indexOfFirst { it.id == stepId }
    val next = step?.let { nextStep(siblings, it) }
    val context = LocalContext.current
    val proofEnabled = settings.nudges.proofOfWork
    var proofKind by remember(stepId) { mutableStateOf<ProofKind?>(null) }
    var proofValue by remember(stepId) { mutableStateOf("") }
    var error by remember(stepId) { mutableStateOf<String?>(null) }
    val photoFailed = stringResource(R.string.j_proof_photo_failed)
    val fileFailed = stringResource(R.string.j_proof_file_failed)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            vm.savePhoto(it) { path ->
                if (path == null) {
                    error = photoFailed
                } else {
                    proofKind = ProofKind.PHOTO
                    proofValue = path
                    error = null
                }
            }
        }
    }
    var shot by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        shot?.takeIf { saved }?.let { uri ->
            vm.savePhoto(uri) { path ->
                if (path == null) {
                    error = photoFailed
                } else {
                    proofKind = ProofKind.PHOTO
                    proofValue = path
                    error = null
                }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            vm.saveFile(it) { path ->
                if (path == null) {
                    error = fileFailed
                } else {
                    proofKind = ProofKind.FILE
                    proofValue = path
                    error = null
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.j_back), tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                stringResource(R.string.j_step_of_n, (index + 1).coerceAtLeast(1), siblings.size.coerceAtLeast(1)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (unitsLoad) {
            ProofUnitsLoad.Loading -> Text(
                stringResource(R.string.a_loading),
                Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ProofUnitsLoad.Failed -> Column(
                Modifier.padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WpError(stringResource(R.string.a_error_generic))
                WpOutlineButton(stringResource(R.string.j_retry), onClick = { retryKey++ })
            }
            is ProofUnitsLoad.Ready -> if (step == null) {
                WpEmpty(
                    title = stringResource(R.string.j_step_missing),
                    hint = stringResource(R.string.j_step_missing_hint),
                    action = { WpOutlineButton(stringResource(R.string.j_back), onClick = onBack) },
                )
            } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Text(step.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                if (proofEnabled) {
                    ProofEditor(
                        step = step,
                        proofKind = proofKind,
                        proofValue = proofValue,
                        onPickPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onCamera = { cameraFile(context).also { shot = it }.let(camera::launch) },
                        onPickFile = { filePicker.launch(arrayOf("*/*")) },
                        onChooseLink = {
                            if (proofKind != ProofKind.LINK) {
                                proofKind = ProofKind.LINK
                                proofValue = ""
                            }
                        },
                        onChooseLine = {
                            if (proofKind != ProofKind.LINE) {
                                proofKind = ProofKind.LINE
                                proofValue = ""
                            }
                        },
                        onValueChange = { proofValue = it },
                        onClear = {
                            proofKind = null
                            proofValue = ""
                        },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.j_it_exists_now), style = MaterialTheme.typography.headlineLarge)
                    step.minutes?.let { minutes ->
                        Text(
                            stringResource(R.string.j_proof_minutes, minutes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!proofEnabled) {
                        step.proof.takeIf { it.isNotBlank() }?.let { doneWhen ->
                            Text(
                                stringResource(R.string.j_done_when_value, doneWhen),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                next?.let { tomorrow ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        WpHairline()
                        Text(
                            stringResource(R.string.j_tomorrow),
                            Modifier.padding(top = 14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(tomorrow.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        val meta = stepMeta(tomorrow.after, tomorrow.minutes)
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            error?.let { WpError(it) }
            vmError?.let { WpError(it.ifBlank { genericError }) }
            WpInkButton(
                text = stringResource(R.string.j_done_for_today),
                enabled = !busy,
                onClick = {
                    val clean = proofValue.trim()
                    val useProof = proofEnabled && proofKind != null && clean.isNotEmpty()
                    vm.completeStep(
                        stepId = stepId,
                        kind = proofKind.takeIf { useProof },
                        value = clean.takeIf { useProof },
                        onDone = onDone,
                    )
                },
            )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProofEditor(
    step: TrackUnit,
    proofKind: ProofKind?,
    proofValue: String,
    onPickPhoto: () -> Unit,
    onCamera: () -> Unit,
    onPickFile: () -> Unit,
    onChooseLink: () -> Unit,
    onChooseLine: () -> Unit,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val hasProof = !proofValue.isBlank() && proofKind != null
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            proofKind == ProofKind.PHOTO && proofValue.isNotBlank() -> PhotoPreview(proofValue)
            proofKind == ProofKind.FILE && proofValue.isNotBlank() -> ProofStageBox {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.j_proof_file), style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(File(proofValue).name.substringAfter('_'), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            (proofKind == ProofKind.LINK || proofKind == ProofKind.LINE) && proofValue.isNotBlank() -> ProofStageBox {
                Text(proofValue, style = MaterialTheme.typography.bodyLarge, color = Ink, textAlign = TextAlign.Center)
            }
            else -> ProofStageBox {
                val prompt = if (step.proof.isNotBlank()) stringResource(R.string.j_done_when_value, step.proof) else stringResource(R.string.j_proof_pick_prompt)
                Text(prompt, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProofChoice(stringResource(R.string.j_proof_photo), proofKind == ProofKind.PHOTO && proofValue.isNotBlank(), onPickPhoto)
            ProofChoice(stringResource(R.string.j_proof_camera), false, onCamera)
            ProofChoice(stringResource(R.string.j_proof_file), proofKind == ProofKind.FILE && proofValue.isNotBlank(), onPickFile)
            ProofChoice(stringResource(R.string.j_proof_link), proofKind == ProofKind.LINK, onChooseLink)
            ProofChoice(stringResource(R.string.j_proof_written), proofKind == ProofKind.LINE, onChooseLine)
        }
        when (proofKind) {
            ProofKind.LINK -> WpField(
                value = proofValue,
                onValueChange = onValueChange,
                placeholder = stringResource(R.string.j_proof_link_hint),
                label = stringResource(R.string.j_proof_link),
                minHeight = 48.dp,
            )
            ProofKind.LINE -> WpField(
                value = proofValue,
                onValueChange = onValueChange,
                placeholder = stringResource(R.string.j_proof_line_hint),
                label = stringResource(R.string.j_proof_written),
                minHeight = 48.dp,
            )
            else -> Unit
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (hasProof) {
                Text(
                    stringResource(if (proofKind == ProofKind.PHOTO) R.string.j_proof_retake else R.string.j_proof_change),
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            if (proofKind == ProofKind.PHOTO) onPickPhoto() else onClear()
                        }
                        .padding(vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (hasProof) {
                Text(
                    stringResource(R.string.j_proof_saved_on_phone),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun ProofStageBox(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ProofStage)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun PhotoPreview(path: String) {
    val bitmap = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ProofStage),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.j_proof_saved_on_phone),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(stringResource(R.string.j_proof_saved_on_phone), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProofChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) AccentTint else SurfaceWhite)
            .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Line, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = Ink)
    }
}

@Composable
private fun stepMeta(after: String, minutes: Int?): String = when {
    after.isNotBlank() && minutes != null -> stringResource(R.string.j_after_minutes, after, minutes)
    after.isNotBlank() -> stringResource(R.string.j_after_value, after)
    minutes != null -> stringResource(R.string.j_minutes_n, minutes)
    else -> ""
}

private fun cameraFile(context: Context): Uri {
    val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}
