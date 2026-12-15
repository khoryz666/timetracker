package com.khoryz666.waypoint.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.DEEPSEEK_MODEL
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpHeader
import com.khoryz666.waypoint.ui.design.WpInfoRow
import com.khoryz666.waypoint.ui.design.WpMuted
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.care.SettingsLoadState
import com.khoryz666.waypoint.ui.care.rememberSettingsLoad
import com.khoryz666.waypoint.ui.theme.Accent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface KeyStatus {
    data class Failed(val error: AiError) : KeyStatus
    data object Saved : KeyStatus
    data object Works : KeyStatus
    data object SaveFailed : KeyStatus
}

/** Settings for optional DeepSeek AI: off by default, 18+/guardian check, encrypted key, budget. */
@Composable
fun AiSettingsScreen(c: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var retryKey by remember { mutableIntStateOf(0) }
    val load by rememberSettingsLoad(c, retryKey)
    var keyInput by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<KeyStatus?>(null) }
    var agePrompt by remember { mutableStateOf(false) }
    var budgetText by remember { mutableStateOf<String?>(null) }
    var budgetError by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    val failedSave = stringResource(R.string.b_ai_action_failed)

    fun updateSettings(change: (Settings) -> Settings) {
        scope.launch {
            actionError = null
            runCatching { c.settings.update(change) }.onFailure { actionError = failedSave }
        }
    }

    fun turnOn() = updateSettings { it.copy(aiEnabled = true) }

    fun saveKey() {
        val key = keyInput.trim()
        if (key.isEmpty()) {
            status = KeyStatus.Failed(AiError.NO_KEY)
            return
        }
        scope.launch {
            try {
                c.settings.setApiKey(key)
                keyInput = ""
                status = KeyStatus.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = KeyStatus.SaveFailed
            }
        }
    }

    fun testKey() {
        if (testing) return
        scope.launch {
            testing = true
            status = null
            try {
                val key = keyInput.trim().ifEmpty { c.settings.apiKey().orEmpty() }
                val result = if (key.isBlank()) AiResult.Err(AiError.NO_KEY, "empty key") else c.ai.testKey(key)
                status = when (result) {
                    is AiResult.Ok -> KeyStatus.Works
                    is AiResult.Err -> KeyStatus.Failed(result.error)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = KeyStatus.Failed(AiError.BAD_RESPONSE)
            } finally {
                testing = false
            }
        }
    }

    fun removeKey() {
        scope.launch {
            try {
                c.settings.setApiKey(null)
                keyInput = ""
                status = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = KeyStatus.SaveFailed
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WpHeader(stringResource(R.string.b_ai_title), onBack = onBack)

        when (val state = load) {
            SettingsLoadState.Loading -> Text(
                stringResource(R.string.a_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is SettingsLoadState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WpError(stringResource(R.string.b_ai_load_error))
                WpOutlineButton(stringResource(R.string.k_retry), onClick = { retryKey++ })
            }
            is SettingsLoadState.Ready -> {
                val s = state.settings
                if (!s.aiEnabled) {
                    WpCard {
                        Text(stringResource(R.string.b_ai_off_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.b_ai_off_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (agePrompt) {
                            Text(stringResource(R.string.b_ai_age_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.b_ai_age_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            WpPrimaryButton(stringResource(R.string.b_ai_age_confirm), onClick = {
                                agePrompt = false
                                updateSettings { it.copy(aiEnabled = true, aiAgeConfirmed = true) }
                            })
                            WpOutlineButton(stringResource(R.string.b_ai_cancel), onClick = { agePrompt = false })
                        } else {
                            WpPrimaryButton(stringResource(R.string.b_ai_turn_on), onClick = {
                                if (s.aiAgeConfirmed) turnOn() else agePrompt = true
                            })
                        }
                    }
                } else {
                    WpCard {
                        Text(stringResource(R.string.b_ai_on_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.b_ai_privacy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        WpOutlineButton(stringResource(R.string.b_ai_turn_off), onClick = { updateSettings { it.copy(aiEnabled = false) } })
                    }

                    WpCard {
                        Text(
                            if (s.hasApiKey) stringResource(R.string.b_ai_key_saved, s.apiKeyHint.orEmpty())
                            else stringResource(R.string.b_ai_key_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SecretField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = stringResource(R.string.b_ai_key_label),
                            placeholder = stringResource(R.string.b_ai_key_placeholder),
                        )
                        WpPrimaryButton(stringResource(R.string.b_ai_save), onClick = ::saveKey)
                        WpOutlineButton(
                            if (testing) stringResource(R.string.b_ai_testing) else stringResource(R.string.b_ai_test),
                            onClick = ::testKey,
                            enabled = !testing,
                        )
                        if (s.hasApiKey) {
                            WpOutlineButton(stringResource(R.string.b_ai_remove), onClick = ::removeKey, enabled = !testing)
                        }
                        when (val st = status) {
                            is KeyStatus.Failed -> WpError(st.error.label())
                            KeyStatus.Saved -> Text(
                                stringResource(R.string.b_ai_save_done),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            KeyStatus.Works -> Text(
                                stringResource(R.string.b_ai_test_ok),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            KeyStatus.SaveFailed -> WpError(stringResource(R.string.b_ai_save_failed))
                            null -> Unit
                        }
                        WpMuted(stringResource(R.string.b_ai_key_hint))
                    }

                    WpCard {
                        WpInfoRow(stringResource(R.string.b_ai_model), DEEPSEEK_MODEL)
                        WpField(
                            value = budgetText ?: formatBudget(s.monthlyBudgetCny),
                            onValueChange = { raw ->
                                budgetText = raw
                                val budget = raw.trim().toDoubleOrNull()
                                budgetError = budget == null || budget < 0
                                if (budget != null && budget >= 0) {
                                    updateSettings { it.copy(monthlyBudgetCny = budget) }
                                }
                            },
                            label = stringResource(R.string.b_ai_budget),
                            placeholder = stringResource(R.string.b_ai_budget_placeholder),
                            keyboardType = KeyboardType.Decimal,
                        )
                        if (budgetError) WpError(stringResource(R.string.b_ai_budget_invalid))
                    }
                }
                actionError?.let { WpError(it) }
                WpMuted(stringResource(R.string.b_ai_fallback))
                WpMuted(stringResource(R.string.k_privacy_rule9))
            }
        }
    }
}

@Composable
private fun SecretField(value: String, onValueChange: (String) -> Unit, label: String, placeholder: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(Accent),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun AiError.label(): String = stringResource(
    when (this) {
        AiError.NO_KEY -> R.string.b_ai_err_no_key
        AiError.INVALID_KEY -> R.string.b_ai_err_invalid_key
        AiError.RATE_LIMIT -> R.string.b_ai_err_rate_limit
        AiError.NETWORK -> R.string.b_ai_err_network
        AiError.BAD_RESPONSE -> R.string.b_ai_err_bad_response
    },
)

private fun formatBudget(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
