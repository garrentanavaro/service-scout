package com.servicescout.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow

/**
 * Heart that saves a technician. Outline in InkTertiary, filled Heat when saved, with a small pop.
 * [circle] puts it on a 40dp sunken circle for top bars (C5); without it the heart sits bare in a card row (C4, C16).
 * [raised] makes that circle white with a shadow, to sit next to a raised back button.
 */
@Composable
fun FavoriteHeart(
    saved: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    raised: Boolean = false,
    iconSize: Dp = 22.dp,
) {
    val pop by animateFloatAsState(
        targetValue = if (saved) 1f else 0.92f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "heartPop",
    )
    Box(
        modifier
            .then(if (circle && raised) Modifier.cardShadow(CircleShape) else Modifier)
            .size(if (circle) 40.dp else 36.dp)
            .clip(CircleShape)
            .then(if (circle) Modifier.background(if (raised) AppColors.Surface else AppColors.SurfaceSunken) else Modifier)
            .toggleable(value = saved, role = Role.Switch, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = stringResource(if (saved) R.string.favorite_remove else R.string.favorite_save),
            tint = if (saved) AppColors.Heat else if (circle) AppColors.InkPrimary else AppColors.InkTertiary,
            modifier = Modifier.size(iconSize).scale(pop),
        )
    }
}

/** "♥ Saved" pill above a saved technician's name on Matches. */
@Composable
fun SavedPill(modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(AppShapes.Pill)
            .background(AppColors.Ember[3])
            .padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = AppColors.Ember[0], modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.favorite_saved_pill), style = AppType.Micro.copy(fontWeight = FontWeight.SemiBold), color = AppColors.Ember[0])
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1)
@Composable
private fun FavoritesPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FavoriteHeart(saved = false, onToggle = {})
            FavoriteHeart(saved = true, onToggle = {})
            FavoriteHeart(saved = false, onToggle = {}, circle = true)
            FavoriteHeart(saved = true, onToggle = {}, circle = true)
        }
        SavedPill()
    }
}
