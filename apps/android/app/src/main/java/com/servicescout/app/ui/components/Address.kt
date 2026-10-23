package com.servicescout.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType

/** The address picked on the map, with the customer's details for the technician. Draws nothing without one. */
@Composable
fun AddressBlock(address: String?, note: String?, modifier: Modifier = Modifier) {
    if (address.isNullOrBlank() && note.isNullOrBlank()) return
    Row(modifier) {
        Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.padding(top = 2.dp).size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            if (!address.isNullOrBlank()) Text(address, style = AppType.Body, color = AppColors.InkPrimary)
            if (!note.isNullOrBlank()) Text(note, style = AppType.BodyMuted)
        }
    }
}
