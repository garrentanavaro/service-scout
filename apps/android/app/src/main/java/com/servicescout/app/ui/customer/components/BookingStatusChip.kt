package com.servicescout.app.ui.customer.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class StatusStyle { AMBER, GREEN, BLUE, RED, DEFAULT }

fun getBookingStatusDisplay(status: String): Pair<String, StatusStyle> = when (status) {
    "PENDING_ACCEPTANCE" -> "Awaiting Confirmation" to StatusStyle.AMBER
    "RESCHEDULE_PROPOSED" -> "Reschedule Proposed" to StatusStyle.AMBER
    "SCHEDULED" -> "Scheduled" to StatusStyle.GREEN
    "IN_PROGRESS" -> "In Progress" to StatusStyle.BLUE
    "COMPLETED" -> "Completed" to StatusStyle.GREEN
    "CANCELLED" -> "Cancelled" to StatusStyle.RED
    else -> status to StatusStyle.DEFAULT
}

@Composable
fun BookingStatusChip(status: String) {
    val (label, style) = getBookingStatusDisplay(status)
    
    val (containerColor, contentColor) = when (style) {
        StatusStyle.AMBER -> Color(0xFFFFF8E1) to Color(0xFFF57F17)
        StatusStyle.GREEN -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        StatusStyle.BLUE  -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        StatusStyle.RED   -> Color(0xFFFFEBEE) to Color(0xFFC62828)
        StatusStyle.DEFAULT -> Color(0xFFEEEEEE) to Color(0xFF616161)
    }
    
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
