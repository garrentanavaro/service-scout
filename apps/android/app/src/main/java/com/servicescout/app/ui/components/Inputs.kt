package com.servicescout.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.segmentShadow

/**
 * Label above a 52dp field, radius 20, SurfaceTrack fill.
 * Focus = Surface + 1.5dp Primary border; error = Ember border + message. [Figma 7:83]
 */
@Composable
fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(
        when {
            error != null -> AppColors.Ember[0]
            focused -> AppColors.Primary
            else -> Color.Transparent
        },
        label = "fieldBorder",
    )
    val fill = if (focused && enabled) AppColors.Surface else AppColors.SurfaceTrack

    Column(modifier) {
        Text(label, style = AppType.Label, color = if (enabled) AppColors.InkSecondary else AppColors.InkTertiary)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = AppType.Body.copy(color = if (enabled) AppColors.InkPrimary else AppColors.InkTertiary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            cursorBrush = SolidColor(AppColors.Primary),
            decorationBox = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(AppShapes.Inner)
                        .background(fill)
                        .border(1.5.dp, border, AppShapes.Inner)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, style = AppType.Body, color = AppColors.InkTertiary)
                        }
                        inner()
                    }
                    if (trailing != null) {
                        Spacer(Modifier.width(8.dp))
                        trailing()
                    }
                }
            },
        )
        val support = error ?: hint
        if (support != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                support,
                style = AppType.Micro,
                color = if (error != null) AppColors.Ember[0] else AppColors.InkSecondary,
            )
        }
    }
}

/** Pill search field on SurfaceTrack. [Figma 7:91] */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = AppType.Body.copy(color = AppColors.InkPrimary),
        cursorBrush = SolidColor(AppColors.Primary),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(AppShapes.Pill)
                    .background(AppColors.SurfaceTrack)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = AppColors.InkSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = AppType.Body, color = AppColors.InkTertiary)
                    inner()
                }
            }
        },
    )
}

/** Selectable pill with an optional count. [Figma 7:100] */
@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    /** Hairline border when unselected, for pills that sit on a white sheet instead of the canvas. */
    outlined: Boolean = false,
) {
    val bg by animateColorAsState(if (selected) AppColors.HeroInk else AppColors.Surface, label = "chipBg")
    val fg = if (selected) AppColors.OnHeroInk else AppColors.InkPrimary
    Row(
        modifier
            .clip(AppShapes.Pill)
            .background(bg)
            .then(if (outlined && !selected) Modifier.border(1.dp, AppColors.SurfaceTrack, AppShapes.Pill) else Modifier)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppType.Label, color = fg, maxLines = 1)
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                count.toString(),
                style = AppType.Micro.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) AppColors.OnHeroInk.copy(alpha = 0.7f) else AppColors.InkSecondary,
            )
        }
    }
}

/**
 * Tappable option card for a short list of choices (Appearance, Required / Optional).
 * Selected = PrimarySoft with a filled radio; the rest sit on SurfaceSunken.
 */
@Composable
fun SelectableOption(
    title: String,
    hint: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(AppShapes.Inner)
            .background(if (selected) AppColors.PrimarySoft else AppColors.SurfaceSunken)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) AppColors.Primary else AppColors.InkPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle, color = AppColors.InkPrimary)
            if (hint != null) Text(hint, style = AppType.BodyMuted)
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) AppColors.Primary else AppColors.InkTertiary,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Pill track on SurfaceTrack, selected segment = HeroInk pill with segment shadow. [Figma 7:132]
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    /** Side padding inside each segment; narrower for long labels in tight rows. */
    segmentPadding: Dp = 18.dp,
) {
    Row(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(40.dp)
            .clip(AppShapes.Pill)
            .background(AppColors.SurfaceTrack)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val bg by animateColorAsState(if (isSelected) AppColors.HeroInk else Color.Transparent, label = "segBg")
            Box(
                Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .then(if (isSelected) Modifier.segmentShadow() else Modifier)
                    .clip(AppShapes.Pill)
                    .background(bg)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = segmentPadding)
                    .defaultMinSize(minHeight = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = AppType.Label.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSelected) AppColors.OnHeroInk else AppColors.InkPrimary.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360)
@Composable
private fun InputsPreview() {
    var text by remember { mutableStateOf("") }
    var seg by remember { mutableIntStateOf(0) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        InputField(text, { text = it }, label = "Email or phone", placeholder = "rina@email.com")
        InputField("12", {}, label = "Password", error = "Password must be at least 6 characters")
        InputField("", {}, label = "Work location", enabled = false, placeholder = "Coming soon")
        SearchField("", {}, placeholder = "Search technicians")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("All", selected = true, onClick = {}, count = 9)
            FilterPill("Awaiting", selected = false, onClick = {}, count = 2)
        }
        SegmentedControl(listOf("I need a repair", "I'm a technician"), seg, { seg = it }, fillWidth = true)
        SegmentedControl(listOf("Active", "Past"), 0, {})
    }
}
