package com.servicescout.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow

/**
 * White floating card: radius 28 (hero: 32), soft card shadow, no border.
 * Optional centered title with a "›" chevron when tappable. [Figma 11:57]
 */
@Composable
fun FloatingCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onTitleClick: (() -> Unit)? = null,
    hero: Boolean = false,
    color: Color = AppColors.Surface,
    onClick: (() -> Unit)? = null,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    /** Overrides the default padding (20, hero 24). */
    contentPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = if (hero) AppShapes.CardXL else AppShapes.Card
    Column(
        modifier
            .cardShadow(shape)
            .clip(shape)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding ?: if (hero) AppSpacing.HeroPadding else AppSpacing.CardPadding),
        horizontalAlignment = horizontalAlignment,
    ) {
        if (title != null) {
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = AppType.Title, color = AppColors.InkPrimary)
                if (onTitleClick != null) Text(" ›", style = AppType.Title, color = AppColors.InkTertiary)
            }
            Spacer(Modifier.height(14.dp))
        }
        content()
    }
}

/** Row inside a container card: title, subtitle, meta line, trailing slot. [Figma 11:164] */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    meta: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = AppSpacing.RowVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = AppType.RowTitle, color = AppColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = AppType.BodyMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (meta != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = meta)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        if (showDivider) HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
    }
}

/** 32dp PrimarySoft circle with a Primary "+" (row trailing action). */
@Composable
fun PlusCircle(onClick: () -> Unit, contentDescription: String?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(AppColors.PrimarySoft)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Add, contentDescription, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
    }
}

/** Colors are looked up on use so they follow Light / Dark. */
enum class InfoTone(private val tone: () -> Color) {
    Neutral({ AppColors.InkSecondary }),
    Butter({ AppColors.Butter }),
    Heat({ AppColors.Heat }),
    Ember({ AppColors.Ember[0] });

    val color: Color get() = tone()
}

/** Tinted banner (tone at 14%): icon, bold title, muted body, optional dismiss. [Figma 11:193] */
@Composable
fun InfoCard(
    tone: InfoTone,
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    onDismiss: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(AppShapes.Inner)
            .background(if (tone == InfoTone.Neutral) AppColors.SurfaceSunken else tone.color.copy(alpha = 0.14f))
            .padding(16.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(AppColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (tone == InfoTone.Butter) AppColors.AccentInk else tone.color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle.copy(fontWeight = FontWeight.Bold), color = AppColors.InkPrimary, maxLines = 2)
            if (body != null) {
                Spacer(Modifier.height(2.dp))
                Text(body, style = AppType.BodyMuted, maxLines = 3)
            }
            if (action != null) {
                Spacer(Modifier.height(10.dp))
                action()
            }
        }
        if (onDismiss != null) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_dismiss),
                tint = AppColors.InkTertiary,
                modifier = Modifier.size(16.dp).clickable(onClick = onDismiss),
            )
        }
    }
}

/**
 * "Budi suggested a new time" card with Accept / Keep actions. [Figma 11:194]
 * [primaryAccept] is false where the screen already has a Primary action (e.g. the FAB on C8).
 */
@Composable
fun ProposalCard(
    technicianName: String,
    proposedTime: String,
    originalTime: String?,
    onAccept: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
    primaryAccept: Boolean = true,
    loading: Boolean = false,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(AppShapes.Card)
            .background(AppColors.Heat.copy(alpha = 0.12f))
            .padding(AppSpacing.CardPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(AppColors.Surface), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Schedule, null, tint = AppColors.Heat, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.proposal_title, technicianName), style = AppType.Label, color = AppColors.InkSecondary)
                Text(proposedTime, style = AppType.Title, color = AppColors.InkPrimary)
            }
        }
        if (originalTime != null) {
            Spacer(Modifier.height(6.dp))
            Text(originalTime, style = AppType.Micro, color = AppColors.InkSecondary)
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            stringResource(R.string.proposal_accept),
            onAccept,
            Modifier.fillMaxWidth(),
            kind = if (primaryAccept) ButtonKind.Primary else ButtonKind.Secondary,
            size = if (primaryAccept) ButtonSize.Large else ButtonSize.Small,
            loading = loading,
        )
        Spacer(Modifier.height(4.dp))
        PillButton(
            stringResource(R.string.proposal_keep),
            onKeep,
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Text,
            size = ButtonSize.Small,
            enabled = !loading,
        )
    }
}

/**
 * Deck of cards: the first card sits on top, each next card tucks 12dp under the one above it,
 * so only its lower part peeks out. Tapping a card expands it. [Figma 11:432]
 * Card content should leave ~12dp of top padding when collapsed so nothing hides under the card above.
 */
@Composable
fun <T> StackedCards(
    items: List<T>,
    expandedIndex: Int?,
    onCardClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    overlap: Dp = 12.dp,
    card: @Composable ColumnScope.(item: T, expanded: Boolean) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(-overlap)) {
        items.forEachIndexed { index, item ->
            val expanded = index == expandedIndex
            Column(
                Modifier
                    .zIndex((items.size - index).toFloat())
                    .fillMaxWidth()
                    .cardShadow(AppShapes.Card)
                    .clip(AppShapes.Card)
                    .background(AppColors.Surface)
                    .clickable { onCardClick(index) }
                    .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 300f))
                    .padding(
                        start = AppSpacing.CardPadding,
                        end = AppSpacing.CardPadding,
                        top = if (index == 0) 16.dp else 16.dp + overlap,
                        bottom = 18.dp,
                    ),
            ) {
                card(item, expanded)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun ContainersPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FloatingCard(Modifier.fillMaxWidth(), title = "Services", onTitleClick = {}) {
            Text("Card content", style = AppType.BodyMuted, textAlign = TextAlign.Center)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            ListRow(
                "AC not cooling",
                subtitle = "My AC is not cooling properly, makes loud noise",
                leading = { CategoryIcon("AC") },
                meta = {
                    MetaChip(MetaType.Rating, "4.8")
                    MetaChip(MetaType.Distance, "2.1 km")
                },
                trailing = { PlusCircle({}, "Request again") },
            )
        }
        InfoCard(InfoTone.Butter, Icons.Rounded.HourglassTop, "Your profile is under review", body = "You'll start getting requests once it's approved.")
        ProposalCard("Budi", "Thu, 3 Oct · 10:00", "Your original time: Wed, 2 Oct · 14:00", {}, {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun StackedCardsPreview() {
    val items = listOf("AC • Today" to DisplayStatus.Scheduled, "Washing Machine • 12 Sep" to DisplayStatus.Completed, "Refrigerator • 2 Aug" to DisplayStatus.BookingCancelled)
    StackedCards(items, expandedIndex = 0, onCardClick = {}, modifier = Modifier.padding(16.dp)) { (title, status), expanded ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppType.RowTitle, modifier = Modifier.weight(1f))
            StatusChip(status)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Text("Budi Santoso · Rp 157.500", style = AppType.BodyMuted)
        }
    }
}
