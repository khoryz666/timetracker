package com.khoryz666.waypoint.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.theme.Accent
import com.khoryz666.waypoint.ui.theme.AccentTint
import com.khoryz666.waypoint.ui.theme.ControlOutline
import com.khoryz666.waypoint.ui.theme.ErrorRed
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.theme.OnInk
import com.khoryz666.waypoint.ui.theme.SurfaceWhite

/** A white 20 dp card with no shadow (rule 5). */
@Composable
fun WpCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** The one accent action on a screen: 52 dp, 14 dp corners, ink text on accent. */
@Composable
fun WpPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    WpButtonBox(text, onClick, modifier, enabled, Accent, MaterialTheme.colorScheme.onPrimary, null)
}

/** Secondary action: outlined, ink text (or white on ink screens via [onInk]). */
@Composable
fun WpOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onInk: Boolean = false,
) {
    WpButtonBox(
        text, onClick, modifier, enabled,
        color = Color.Transparent,
        contentColor = if (onInk) Color.White else MaterialTheme.colorScheme.onSurface,
        border = if (onInk) OnInk else MaterialTheme.colorScheme.outline,
    )
}

/** Dark ink action, used where the main action is not accent (07 Done for today, 12 Rest today). */
@Composable
fun WpInkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    WpButtonBox(text, onClick, modifier, enabled, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary, null)
}

@Composable
private fun WpButtonBox(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    color: Color,
    contentColor: Color,
    border: Color?,
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) color else color.copy(alpha = 0.4f))
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(14.dp)) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = contentColor.copy(alpha = if (enabled) 1f else 0.5f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A plain input field: 56 dp, 1 dp control outline, 14 dp corners (Log's search field is taller). */
@Composable
fun WpField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    minHeight: Dp = 56.dp,
    strongBorder: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    if (strongBorder) 2.dp else 1.dp,
                    if (strongBorder) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    inner()
                }
            },
        )
    }
}

/** A label/value row separated by a hairline, used on Life, Review and detail screens. */
@Composable
fun WpInfoRow(label: String, value: String, bordered: Boolean = true) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
        if (bordered) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

/** One numbered step row (03 FirstSteps). */
@Composable
fun WpStepRow(index: Int, title: String, proof: String, active: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (active) Accent else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Text(index.toString(), style = MaterialTheme.typography.labelMedium, color = if (active) Ink else MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (proof.isNotBlank()) Text(proof, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Standard header: optional back arrow + title (rule 5: back navigation everywhere). */
@Composable
fun WpHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text("‹", color = MaterialTheme.colorScheme.onSurface, style = TextStyle(fontSize = 34.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal))
            }
            if (backLabel != null) {
                Text(backLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
            }
        }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, maxLines = 2)
        actions()
    }
}

/** A small inline error with words, never colour alone (rule 5). */
@Composable
fun WpError(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** Empty state, same style everywhere. */
@Composable
fun WpEmpty(title: String, hint: String? = null, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

/** Screen container padding used by the wireframes: 24 dp sides, bottom safe area. */
val ScreenPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)

/** Divider line. */
@Composable
fun WpHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Muted helper line, one line (rule 5). */
@Composable
fun WpMuted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Red error over ink or ground, with icon so it is not colour alone. */
@Composable
fun WpErrorRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Suppress("unused")
private val unusedTokens = listOf(Line, Muted, SurfaceWhite, ErrorRed, ControlOutline, AccentTint, Ink)
