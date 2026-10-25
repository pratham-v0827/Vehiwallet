@file:OptIn(ExperimentalLayoutApi::class)
package com.pratha.vehiwallet.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.core.designsystem.theme.NumericStyle
import com.pratha.vehiwallet.core.designsystem.theme.Radius
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.core.designsystem.theme.statusColors

/** The one card surface: raised fill, hairline border, large radius. Clickable when [onClick] is set. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    spacing: Dp = Spacing.md,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick != null) Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = statusColors.card, border = border, content = body)
    else Surface(modifier.fillMaxWidth(), shape = shape, color = statusColors.card, border = border, content = body)
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (action != null) TextButton(onAction, contentPadding = PaddingValues(horizontal = Spacing.sm)) { Text(action) }
    }
}

/** Small uppercase-free label above a group of fields inside a card. */
@Composable
fun FieldGroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun SupportingText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.5f), tint = tint)
    }
}

/** A metric: label, large value and an optional supporting line. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null, supporting: String? = null) {
    AppCard(modifier, spacing = Spacing.xs, contentPadding = PaddingValues(Spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = MaterialTheme.typography.headlineSmall.merge(NumericStyle), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (supporting != null) SupportingText(supporting, maxLines = 2)
    }
}

/** Two tiles per row. */
@Composable
fun StatGrid(tiles: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A list entry: icon badge, title and subtitle, trailing value. Used for history, activity and settings. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: ImageVector? = null,
    leadingContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    leadingTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailing: String? = null,
    trailingSupporting: String? = null,
    showChevron: Boolean = false,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        if (leading != null) IconBadge(leading, container = leadingContainer, tint = leadingTint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = titleColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) SupportingText(subtitle, maxLines = 2)
        }
        if (trailing != null || trailingSupporting != null) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyLarge.merge(NumericStyle), fontWeight = FontWeight.SemiBold)
            if (trailingSupporting != null) SupportingText(trailingSupporting)
        }
        if (showChevron) Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Rows inside one card, separated by inset dividers. */
@Composable
fun GroupedList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier, contentPadding = PaddingValues(vertical = Spacing.xs), spacing = 0.dp, content = content)
}

@Composable
fun InsetDivider() = HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant)

enum class BannerKind { Info, Success, Warning, Error }

/** Inline status message. Prefer this over toasts for anything the user must act on. */
@Composable
fun Banner(text: String, modifier: Modifier = Modifier, kind: BannerKind = BannerKind.Info, title: String? = null,
           actionLabel: String? = null, onAction: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val (container, content, icon) = when (kind) {
        BannerKind.Info -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, Icons.Outlined.Info)
        BannerKind.Success -> Triple(statusColors.successContainer, statusColors.onSuccessContainer, Icons.Outlined.CheckCircle)
        BannerKind.Warning -> Triple(statusColors.warningContainer, statusColors.onWarningContainer, Icons.Outlined.WarningAmber)
        BannerKind.Error -> Triple(colors.errorContainer, colors.onErrorContainer, Icons.Outlined.ErrorOutline)
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(Radius.md), color = container, contentColor = content) {
        Row(Modifier.padding(start = Spacing.md, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top) {
            Icon(icon, null, Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            if (actionLabel != null) TextButton(onAction, Modifier.offset(y = (-10).dp),
                colors = ButtonDefaults.textButtonColors(contentColor = content)) { Text(actionLabel, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier,
               actionLabel: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(vertical = Spacing.section, horizontal = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        IconBadge(icon, size = 56.dp, container = MaterialTheme.colorScheme.surfaceContainerHigh, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null) FilledTonalButton(onAction, Modifier.padding(top = Spacing.sm)) { Text(actionLabel) }
    }
}

/** Outlined text field with the app's shape, units as prefix/suffix, and error text in place of supporting text. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    prefix: String? = null,
    suffix: String? = null,
    supporting: String? = null,
    error: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value, onValueChange, modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = placeholder?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        prefix = prefix?.let { { Text(it, style = NumericStyle) } },
        suffix = suffix?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        leadingIcon = leadingIcon?.let { { Icon(it, null) } },
        trailingIcon = trailing,
        isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(Radius.md),
        textStyle = LocalTextStyle.current.merge(NumericStyle),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            unfocusedContainerColor = statusColors.card, focusedContainerColor = statusColors.card,
            errorContainerColor = statusColors.card, disabledContainerColor = statusColors.card)
    )
}

/** Single choice from a few options, wrapped onto more lines when needed. */
@Composable
fun ChoiceChips(options: List<String>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        options.forEach { option ->
            FilterChip(option.equals(selected, ignoreCase = true), { onSelect(option) }, label = { Text(option) },
                leadingIcon = if (option.equals(selected, ignoreCase = true)) ({ Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)) }) else null)
        }
    }
}

/**
 * A fuel gauge: nine stops from E (0) to F (8), as on a dashboard. Each stop is a 48 dp target and is
 * announced as "Fuel level N of 8".
 */
@Composable
fun FuelGaugeSelector(level: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, isError: Boolean = false, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(Modifier.fillMaxWidth().height(Spacing.touch), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("E", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.width(14.dp))
            (0..8).forEach { stop ->
                val filled = level != null && stop <= level
                val fill by animateColorAsState(when {
                    filled && (level ?: 0) <= 1 -> colors.tertiary
                    filled -> colors.primary
                    else -> colors.surfaceContainerHighest
                }, label = "gauge")
                Box(Modifier.weight(1f).fillMaxHeight()
                    .semantics { contentDescription = "Fuel level $stop of 8"; selected = stop == level }
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(stop) },
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(if (stop == level) 28.dp else 20.dp).clip(RoundedCornerShape(4.dp)).background(fill)
                        .then(if (isError && level == null) Modifier.border(1.dp, colors.error, RoundedCornerShape(4.dp)) else Modifier))
                }
            }
            Text("F", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.width(14.dp), textAlign = TextAlign.End)
        }
        Text(
            when (level) {
                null -> if (isError) "Select the level the gauge showed before filling" else "Tap the level the gauge showed before filling"
                0 -> "Empty (0 of 8)"
                8 -> "Full (8 of 8)"
                else -> "$level of 8 bars"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isError && level == null) colors.error else colors.onSurfaceVariant
        )
    }
}

/** Full-width primary action with a busy state. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                  busy: Boolean = false, icon: ImageVector? = null) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled && !busy, shape = RoundedCornerShape(Radius.md)) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        else if (icon != null) Icon(icon, null, Modifier.size(18.dp))
        if (busy || icon != null) Spacer(Modifier.width(Spacing.sm))
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

/** Label/value pair in a details list. */
@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text(label, Modifier.weight(0.9f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1.1f), style = MaterialTheme.typography.bodyMedium.merge(NumericStyle), textAlign = TextAlign.End)
    }
}
