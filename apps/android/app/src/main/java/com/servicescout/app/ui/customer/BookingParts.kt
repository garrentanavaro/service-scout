package com.servicescout.app.ui.customer

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import java.util.Calendar

/** Booking dates start tomorrow (same rule as before: minDate = now + 1 day). */
fun defaultBookingTime(): Calendar = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, 10)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

/** Native date picker (restyled through the theme's colorAccent). Customers book from tomorrow; technicians may suggest today. */
fun showBookingDatePicker(context: Context, current: Calendar, minDaysAhead: Int = 1, onPicked: (Calendar) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day ->
            onPicked((current.clone() as Calendar).apply { set(year, month, day) })
        },
        current.get(Calendar.YEAR),
        current.get(Calendar.MONTH),
        current.get(Calendar.DAY_OF_MONTH),
    ).apply {
        datePicker.minDate = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, minDaysAhead)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
    }.show()
}

/** Native 24h time picker. */
fun showBookingTimePicker(context: Context, current: Calendar, onPicked: (Calendar) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute ->
            onPicked((current.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            })
        },
        current.get(Calendar.HOUR_OF_DAY),
        current.get(Calendar.MINUTE),
        true,
    ).show()
}

/** Date then time, back to back ("Choose a time" → C6). */
fun pickBookingDateTime(context: Context, start: Calendar, minDaysAhead: Int = 1, onPicked: (Calendar) -> Unit) {
    showBookingDatePicker(context, start, minDaysAhead) { withDate ->
        showBookingTimePicker(context, withDate, onPicked)
    }
}

/** The picked local time as UTC ISO-8601, which is what the API expects. */
fun Calendar.toApiIso(): String = Formatters.toIsoUtc(time)

@Composable
fun TechnicianSummaryRow(match: TechnicianMatch, categoryName: String?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AvatarSphere(match.name, size = 48.dp, photoUrl = match.avatarUrl)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(match.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
            val meta = listOfNotNull(
                categoryName,
                "★ ${Formatters.rating(match.rating)} (${match.totalReviews})",
                Formatters.distance(match.distanceKm),
            ).joinToString(" · ")
            Text(meta, style = AppType.Micro.copy(fontSize = 12.sp, lineHeight = 16.sp), color = AppColors.InkSecondary)
        }
    }
}

@Composable
private fun PickerPill(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(AppShapes.Pill)
            .background(AppColors.SurfaceSunken)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.InkPrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = AppType.RowTitle, color = AppColors.InkPrimary)
    }
}

/** C6 body: technician, date/time pills (native pickers), price breakdown, reassurance line. */
@Composable
fun BookingSummary(
    match: TechnicianMatch,
    categoryName: String?,
    at: Calendar,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        TechnicianSummaryRow(match, categoryName)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PickerPill(Icons.Outlined.CalendarToday, Formatters.date(at.time), onPickDate)
            PickerPill(Icons.Outlined.Schedule, Formatters.time(at.time), onPickTime)
        }
        Spacer(Modifier.height(18.dp))
        PriceBreakdown(priceFromService(match.basePrice), divider = false)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.booking_note, firstName(match.name)),
            style = AppType.Micro.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = AppColors.InkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
