package com.servicescout.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.servicescout.app.R

/** "just now", "5 hours ago", "1 day ago"; a week or more shows the date ("29 Sep 2026"). */
@Composable
fun relativeAgo(iso: String?): String = when (val ago = Formatters.ago(iso)) {
    null -> "–"
    Formatters.Ago.JustNow -> stringResource(R.string.time_just_now)
    is Formatters.Ago.Hours -> pluralStringResource(R.plurals.time_hours_ago, ago.count, ago.count)
    is Formatters.Ago.Days -> pluralStringResource(R.plurals.time_days_ago, ago.count, ago.count)
    is Formatters.Ago.OnDate -> ago.date
}
