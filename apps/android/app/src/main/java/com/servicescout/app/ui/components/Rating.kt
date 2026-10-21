package com.servicescout.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType

/** Read-only 0–5 stars (filled Accent, empty in a track tint), read out as "4 out of 5 stars". */
@Composable
fun RatingStars(rating: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val value = rating.coerceIn(0, 5)
    val description = pluralStringResource(R.plurals.cd_rating_stars, value, value)
    Row(modifier.clearAndSetSemantics { contentDescription = description }) {
        repeat(5) { i ->
            Icon(
                if (i < value) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = if (i < value) AppColors.Accent else AppColors.SurfaceTrack,
                modifier = Modifier.size(size),
            )
        }
    }
}

/** Tappable 1–5 star picker for writing a review. Each star is a 48dp target. */
@Composable
fun StarPicker(rating: Int, onRatingChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..5).forEach { value ->
            val description = pluralStringResource(R.plurals.cd_rating_stars, value, value)
            Icon(
                if (value <= rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = description,
                tint = if (value <= rating) AppColors.Accent else AppColors.InkTertiary,
                modifier = Modifier
                    .clip(CircleShape)
                    .selectable(selected = value == rating, role = Role.RadioButton) { onRatingChange(value) }
                    .padding(6.dp)
                    .size(36.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1)
@Composable
private fun RatingPreview() {
    var rating by remember { mutableIntStateOf(4) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RatingStars(4)
        StarPicker(rating, { rating = it })
        Text("Picked $rating", style = AppType.Label)
    }
}
