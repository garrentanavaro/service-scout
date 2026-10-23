package com.servicescout.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import com.servicescout.app.data.remote.mediaUrl
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.rememberReducedMotion

/** White text on dark sphere steps (1–2), dark SphereInk on light steps (3–4). */
fun onSphereColor(base: Color): Color = if (base.luminance() > 0.45f) AppColors.SphereInk else AppColors.White

/** Glossy fill: radial highlight at 35%/30% plus a 1dp white rim at 25%. Clip to a circle first. */
fun Modifier.glossySphere(base: Color) = drawBehind {
    drawCircle(
        Brush.radialGradient(
            listOf(lerp(base, AppColors.White, 0.18f), base),
            center = Offset(size.width * 0.35f, size.height * 0.3f),
            radius = size.minDimension * 0.8f,
        ),
    )
    drawCircle(AppColors.White.copy(alpha = 0.25f), style = Stroke(1.dp.toPx()))
}

@Composable
private fun SphereValueText(value: String, unit: String?, color: Color, compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = if (compact) AppType.SphereValue.copy(fontSize = 17.sp, lineHeight = 19.sp) else AppType.SphereValue,
            color = color,
            maxLines = 1,
        )
        if (unit != null) {
            Text(unit, style = AppType.SphereUnit, color = color.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}

@Composable
private fun SphereLabel(label: String?, width: Dp) {
    if (label == null) return
    Spacer(Modifier.height(6.dp))
    Text(
        label,
        style = AppType.Label,
        color = AppColors.InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = width + 16.dp),
    )
}

/** Glossy filled sphere: number inside, label below. [Figma 8:103] */
@Composable
fun Sphere(
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    unit: String? = null,
    label: String? = null,
    size: Dp = 72.dp,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).clip(CircleShape).glossySphere(color), contentAlignment = Alignment.Center) {
            SphereValueText(value, unit, onSphereColor(color), compact = size < 72.dp)
        }
        SphereLabel(label, size)
    }
}

/** Neutral sphere: Surface fill with a 1dp SurfaceTrack border, number in InkPrimary. */
@Composable
fun NeutralSphere(
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    label: String? = null,
    size: Dp = 72.dp,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(AppColors.Surface)
                .border(1.dp, AppColors.SurfaceTrack, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SphereValueText(value, unit, AppColors.InkPrimary, compact = size < 72.dp)
        }
        SphereLabel(label, size)
    }
}

/**
 * Liquid-fill sphere: pale body (18%), solid color rises from the bottom with a slightly curved
 * surface. Fill animates with a small overshoot. [Figma 8:256]
 */
@Composable
fun LiquidSphere(
    fill: Float,
    color: Color,
    modifier: Modifier = Modifier,
    value: String? = null,
    unit: String? = null,
    label: String? = null,
    size: Dp = 72.dp,
) {
    val reducedMotion = rememberReducedMotion()
    val level by animateFloatAsState(
        targetValue = fill.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.7f, stiffness = 200f),
        label = "liquid",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .drawBehind {
                    drawCircle(color.copy(alpha = 0.18f))
                    val top = this.size.height * (1f - level)
                    val wave = Path().apply {
                        moveTo(0f, top)
                        quadraticBezierTo(this@drawBehind.size.width / 2, top - 6.dp.toPx(), this@drawBehind.size.width, top)
                        lineTo(this@drawBehind.size.width, this@drawBehind.size.height)
                        lineTo(0f, this@drawBehind.size.height)
                        close()
                    }
                    drawPath(
                        wave,
                        Brush.radialGradient(
                            listOf(lerp(color, AppColors.White, 0.18f), color),
                            center = Offset(this.size.width * 0.35f, this.size.height * 0.3f),
                            radius = this.size.minDimension * 0.8f,
                        ),
                    )
                    drawCircle(AppColors.White.copy(alpha = 0.25f), style = Stroke(1.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (value != null) {
                val textColor = if (level > 0.55f) onSphereColor(color) else lerp(color, AppColors.HeroInk, 0.35f)
                SphereValueText(value, unit, textColor, compact = size < 72.dp)
            }
        }
        SphereLabel(label, size)
    }
}

/** Icon + sphere color for a service category, matched by name; unknown names get the neutral sphere. */
data class CategoryVisual(val icon: ImageVector, val color: Color?)

fun categoryVisual(name: String): CategoryVisual {
    val n = name.lowercase()
    return when {
        n.contains("washing") || n.contains("laundry") -> CategoryVisual(Icons.Rounded.LocalLaundryService, AppColors.Mint[1])
        n.contains("refrigerator") || n.contains("fridge") || n.contains("freezer") -> CategoryVisual(Icons.Rounded.Kitchen, AppColors.Slate[2])
        n.contains("heater") -> CategoryVisual(Icons.Rounded.LocalFireDepartment, AppColors.Ember[1])
        n == "ac" || n.startsWith("ac ") || n.contains("air cond") -> CategoryVisual(Icons.Rounded.AcUnit, AppColors.Ice[0])
        else -> CategoryVisual(Icons.Rounded.Build, null)
    }
}

/** Category icon inside a sphere, without label. Used in rows, chips and cards. */
@Composable
fun CategoryIcon(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val visual = categoryVisual(name)
    val base = visual.color
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (base != null) Modifier.glossySphere(base)
                else Modifier.background(AppColors.Surface).border(1.dp, AppColors.SurfaceTrack, CircleShape)
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            visual.icon,
            contentDescription = null,
            tint = if (base != null) onSphereColor(base) else AppColors.InkSecondary,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

/** 64dp category sphere + name + price; selected = 2dp Primary ring. [Figma 8:317] */
@Composable
fun CategorySphere(
    name: String,
    modifier: Modifier = Modifier,
    price: Double? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    size: Dp = 64.dp,
) {
    Column(
        modifier
            .width(size + 26.dp)
            .then(if (onClick != null) Modifier.clip(AppShapes.Inner).clickable(role = Role.RadioButton, onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(size + 8.dp)
                .border(2.dp, if (selected) AppColors.Primary else Color.Transparent, CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            CategoryIcon(name, size = size)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = AppType.Body.copy(fontSize = 14.sp, lineHeight = 18.sp),
            color = AppColors.InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (price != null) {
            Spacer(Modifier.height(2.dp))
            Text(Formatters.rupiah(price), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary, maxLines = 1)
        }
    }
}

/** Initials on a slate gradient (the data has no photos). Sizes 40 / 48 / 72. [Figma 8:324] */
@Composable
fun AvatarSphere(name: String, modifier: Modifier = Modifier, size: Dp = 48.dp, photoUrl: String? = null) {
    val style: TextStyle = when {
        size >= 72.dp -> AppType.SerifName.copy(fontSize = 26.sp)
        size >= 48.dp -> AppType.Title
        else -> AppType.Label
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(AppColors.Slate[1], AppColors.Slate[0])))
            .drawBehind { drawCircle(AppColors.White.copy(alpha = 0.25f), style = Stroke(1.dp.toPx())) },
        contentAlignment = Alignment.Center,
    ) {
        Text(Formatters.initials(name), style = style, color = AppColors.White, maxLines = 1)
        // The initials stay underneath while the photo loads, and if it fails
        mediaUrl(photoUrl)?.let { url ->
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

/**
 * 128dp ring, 12dp round-cap stroke on SurfaceTrack, Accent progress with a soft glow,
 * Surface inner disc. Booking steps are 20% each. [Figma 8:377]
 */
@Composable
fun HeroRing(
    progress: Float,
    modifier: Modifier = Modifier,
    diameter: Dp = 128.dp,
    pill: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val sweep by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(900, easing = com.servicescout.app.ui.util.Motion.EmphasizedDecelerate),
        label = "ring",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 12.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(inset, inset)
                drawArc(AppColors.SurfaceTrack, -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                if (sweep > 0f) {
                    // Soft glow under the progress arc
                    drawArc(
                        AppColors.Accent.copy(alpha = 0.22f), -90f, 360f * sweep, false, topLeft, arcSize,
                        style = Stroke(stroke + 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        AppColors.Accent, -90f, 360f * sweep, false, topLeft, arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Box(
                Modifier
                    .size(diameter - 36.dp)
                    .cardShadow(CircleShape)
                    .clip(CircleShape)
                    .background(AppColors.Surface),
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
        if (pill != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                pill,
                style = AppType.Label,
                color = AppColors.InkPrimary,
                modifier = Modifier
                    .cardShadow(AppShapes.Pill)
                    .clip(AppShapes.Pill)
                    .background(AppColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** Convenience overload: a ScoreRing number/time in the center, optional caption under it. */
@Composable
fun HeroRing(
    progress: Float,
    centerText: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    diameter: Dp = 128.dp,
    pill: String? = null,
) {
    HeroRing(progress, modifier, diameter, pill) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerText,
                style = if (centerText.length > 5) AppType.Title else AppType.ScoreRing.copy(fontSize = if (diameter < 128.dp) 28.sp else 36.sp),
                color = AppColors.HeroInk,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            if (caption != null) Text(caption, style = AppType.Micro, color = AppColors.InkSecondary, maxLines = 1)
        }
    }
}

enum class TimelineState { Done, Current, Upcoming }

/** Vertical step with a small sphere: filled = done, half liquid = current, pale = upcoming. [Figma 8:402] */
@Composable
fun TimelineStep(
    state: TimelineState,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isLast: Boolean = false,
) {
    Row(modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            when (state) {
                TimelineState.Done -> Box(
                    Modifier.size(20.dp).clip(CircleShape).background(AppColors.Primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = AppColors.OnPrimary, modifier = Modifier.size(13.dp)) }
                TimelineState.Current -> LiquidSphere(fill = 0.5f, color = AppColors.Accent, size = 20.dp)
                TimelineState.Upcoming -> Box(
                    Modifier.size(20.dp).clip(CircleShape).background(AppColors.SurfaceSunken)
                        .border(1.dp, AppColors.SurfaceTrack, CircleShape),
                )
            }
            if (!isLast) {
                Box(
                    Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 2.dp)
                        .background(if (state == TimelineState.Done) AppColors.Primary.copy(alpha = 0.4f) else AppColors.Hairline),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(bottom = if (isLast) 0.dp else 16.dp)) {
            Text(
                title,
                style = AppType.RowTitle.copy(fontSize = 15.sp),
                color = if (state == TimelineState.Upcoming) AppColors.InkTertiary else AppColors.InkPrimary,
            )
            if (subtitle != null) Text(subtitle, style = AppType.Micro, color = AppColors.InkSecondary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 380)
@Composable
private fun SpheresPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Sphere("4.8", AppColors.Slate[0], unit = "★", label = "Rating")
            Sphere("150k", AppColors.Ice[1], unit = "Rp", label = "AC")
            NeutralSphere("25", label = "Reviews")
            LiquidSphere(0.6f, AppColors.Accent, value = "3", unit = "of 5", label = "Today")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CategorySphere("AC", price = 150000.0, selected = true)
            CategorySphere("Washing Machine", price = 120000.0)
            CategorySphere("Refrigerator", price = 130000.0)
            CategorySphere("Water Heater", price = 100000.0)
            CategorySphere("Oven", price = 90000.0)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere("Budi Santoso", size = 40.dp)
            AvatarSphere("Andi Pratama", size = 48.dp)
            AvatarSphere("Joko Susilo", size = 72.dp)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun HeroRingPreview() {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        HeroRing(0.6f, "14:00", caption = "Thu, 3 Oct", pill = "Scheduled")
        HeroRing(0f, "Nothing broken today")
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 320)
@Composable
private fun TimelinePreview() {
    Column(Modifier.padding(16.dp)) {
        TimelineStep(TimelineState.Done, "Requested", subtitle = "Wed, 2 Oct · 09:12")
        TimelineStep(TimelineState.Done, "Sent to technician")
        TimelineStep(TimelineState.Current, "Confirmed", subtitle = "Waiting for Budi")
        TimelineStep(TimelineState.Upcoming, "In progress")
        TimelineStep(TimelineState.Upcoming, "Done", isLast = true)
    }
}
