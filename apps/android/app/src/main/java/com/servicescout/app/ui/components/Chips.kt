package com.servicescout.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.util.rememberReducedMotion
import kotlinx.coroutines.delay

enum class MetaType { Rating, Distance, Price }

/** 18dp colored glyph + value: ★ rating (Accent), distance (Ice), price tag (Heat). [Figma 7:173] */
@Composable
fun MetaChip(type: MetaType, value: String, modifier: Modifier = Modifier) {
    val (color, description) = when (type) {
        MetaType.Rating -> AppColors.Accent to stringResource(R.string.cd_rating)
        MetaType.Distance -> AppColors.Ice[0] to stringResource(R.string.cd_distance)
        MetaType.Price -> AppColors.Heat to stringResource(R.string.cd_price)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            when (type) {
                MetaType.Rating -> Icon(Icons.Outlined.StarOutline, description, tint = AppColors.White, modifier = Modifier.size(12.dp))
                MetaType.Distance -> Icon(Icons.Rounded.NearMe, description, tint = AppColors.White, modifier = Modifier.size(11.dp))
                MetaType.Price -> Icon(Icons.Outlined.LocalOffer, description, tint = AppColors.White, modifier = Modifier.size(11.dp))
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(value, style = AppType.Micro, color = AppColors.InkPrimary, maxLines = 1)
    }
}

/** Header pill: icon + number (active bookings / new requests / pending reviews). [Figma 7:174] */
@Composable
fun CounterPill(
    icon: ImageVector,
    count: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .cardShadow(AppShapes.Pill)
            .height(36.dp)
            .clip(AppShapes.Pill)
            .background(AppColors.Surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val reducedMotion = rememberReducedMotion()
        val shown by animateIntAsState(count, if (reducedMotion) snap() else tween(800), label = "counter")
        Icon(icon, contentDescription, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(shown.toString(), style = AppType.Title, color = AppColors.InkPrimary)
    }
}

/** 6dp dots; active = Primary (stretched), inactive = InkTertiary @ 50%. [Figma 7:215] */
@Composable
fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val active = index == selected
            val width by animateDpAsState(if (active) 18.dp else 6.dp, label = "dotWidth")
            val color by animateColorAsState(
                if (active) AppColors.Primary else AppColors.InkTertiary.copy(alpha = 0.5f),
                label = "dotColor",
            )
            Box(Modifier.size(width = width, height = 6.dp).clip(AppShapes.Pill).background(color))
        }
    }
}

enum class ToastTone { Neutral, Primary }

/** Short confirmation shown above the bottom nav ("You're online", "Profile saved"). [Figma 7:222] */
@Composable
fun ToastMessage(message: String, modifier: Modifier = Modifier, tone: ToastTone = ToastTone.Neutral) {
    Row(
        modifier
            .cardShadow(AppShapes.Pill)
            .clip(AppShapes.Pill)
            .background(if (tone == ToastTone.Primary) AppColors.Primary else AppColors.HeroInk)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (tone == ToastTone.Primary) AppColors.OnPrimary else AppColors.OnHeroInk
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(message, style = AppType.Label, color = ink)
    }
}

@Stable
class ToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var tone by mutableStateOf(ToastTone.Neutral)
        private set
    internal var serial by mutableStateOf(0)
        private set

    fun show(message: String, tone: ToastTone = ToastTone.Neutral) {
        this.message = message
        this.tone = tone
        serial++
    }

    fun dismiss() {
        message = null
    }
}

@Composable
fun rememberToastState() = remember { ToastState() }

/** Hosts a [ToastState]; auto-dismisses after 2.5s. Place it above the bottom nav / CTA panel. */
@Composable
fun ToastHost(state: ToastState, modifier: Modifier = Modifier) {
    LaunchedEffect(state.serial) {
        if (state.message != null) {
            delay(2_500)
            state.dismiss()
        }
    }
    AnimatedVisibility(
        visible = state.message != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        ToastMessage(state.message.orEmpty(), tone = state.tone)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1)
@Composable
private fun ChipsPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetaChip(MetaType.Rating, "4.8 (25)")
            MetaChip(MetaType.Distance, "2.1 km")
            MetaChip(MetaType.Price, "Rp150k")
        }
        CounterPill(Icons.Rounded.Build, 2, contentDescription = "Active bookings")
        PageDots(count = 3, selected = 1)
        ToastMessage("You're online. Customers can find you now.")
        ToastMessage("Profile saved", tone = ToastTone.Primary)
    }
}
